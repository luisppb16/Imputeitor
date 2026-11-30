import {mkdirSync, writeFileSync} from 'node:fs'
import {dirname} from 'node:path'
import type {E2EFixtures} from './fixtures'
import {FIXTURES_PATH} from './fixtures'

const API_URL = process.env.E2E_API_URL ?? 'http://localhost:8080'
const MAILDEV_URL = process.env.E2E_MAILDEV_URL ?? 'http://localhost:1080'
const ADMIN_EMPLOYEE = '000001'
const ADMIN_EMAIL = 'admin@imputar.com'
const ADMIN_PASSWORD = process.env.E2E_ADMIN_PASSWORD ?? 'AdminPass123!'
const USER_PASSWORD = process.env.E2E_USER_PASSWORD ?? 'UserPass123!'

type ApiEnvelope<T> = {
    success: boolean
    message?: string
    data: T
}

type LoginData = {
    token?: string
    user: {
        id: string
        employeeNumber: string
        fullName: string
    }
    activationRequired: boolean
}

type UserData = {
    id: string
    employeeNumber: string
    fullName: string
}

type ProjectData = {
    id: string
    code: string
    name: string
}

type Mail = {
    to: Array<{ address: string }>
    subject: string
    text?: string
    html?: string
}

const waitForHttp = async (url: string, label: string) => {
    const deadline = Date.now() + 60_000
    while (Date.now() < deadline) {
        const response = await fetch(url).catch(() => null)
        if (response?.ok) {
            return
        }
        await new Promise((resolve) => setTimeout(resolve, 500))
    }
    throw new Error(`El stack E2E no responde en ${label}: ${url}`)
}

const api = async <T>(path: string, init: RequestInit = {}): Promise<T> => {
    const response = await fetch(`${API_URL}${path}`, {
        ...init,
        headers: {
            'Content-Type': 'application/json',
            ...(init.headers ?? {}),
        },
    })
    const text = await response.text()
    if (!response.ok) {
        throw new Error(`${init.method ?? 'GET'} ${path} -> ${response.status}: ${text}`)
    }
    const envelope = JSON.parse(text) as ApiEnvelope<T>
    if (!envelope.success) {
        throw new Error(envelope.message ?? `Fallo de API en ${path}`)
    }
    return envelope.data
}

const tryLogin = async (employeeNumber: string, password: string): Promise<LoginData | null> => {
    const response = await fetch(`${API_URL}/api/auth/login`, {
        method: 'POST',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({employeeNumber, password}),
    })
    if (response.status === 401) {
        return null
    }
    const text = await response.text()
    if (!response.ok) {
        throw new Error(`Login ${employeeNumber} -> ${response.status}: ${text}`)
    }
    const envelope = JSON.parse(text) as ApiEnvelope<LoginData>
    if (!envelope.success) {
        throw new Error(envelope.message ?? `Login fallido para ${employeeNumber}`)
    }
    return envelope.data
}

const requestActivation = async (employeeNumber: string) =>
    api<void>('/api/auth/activation/resend', {
        method: 'POST',
        body: JSON.stringify({employeeNumber}),
    })

const activateAccount = async (token: string, password: string) =>
    api<void>('/api/auth/activate', {
        method: 'POST',
        body: JSON.stringify({token, newPassword: password}),
    })

const waitForMail = async (address: string, subjectFragment: string): Promise<Mail> => {
    const deadline = Date.now() + 20_000
    while (Date.now() < deadline) {
        const response = await fetch(`${MAILDEV_URL}/email`).catch(() => null)
        if (response?.ok) {
            const messages = (await response.json()) as Mail[]
            const match = messages.find(
                (message) =>
                    message.subject.includes(subjectFragment) &&
                    message.to.some((recipient) => recipient.address === address),
            )
            if (match) {
                return match
            }
        }
        await new Promise((resolve) => setTimeout(resolve, 500))
    }
    throw new Error(`No llegó el correo "${subjectFragment}" a ${address}`)
}

const extractActivationToken = (mail: Mail): string => {
    const content = `${mail.text ?? ''}\n${mail.html ?? ''}`
    const match = content.match(/token=([0-9a-f-]{36})/i)
    if (!match) {
        throw new Error('El correo de activación no contiene un token válido')
    }
    return match[1]
}

const loginOrActivate = async (
    employeeNumber: string,
    email: string,
    password: string,
): Promise<string> => {
    const existing = await tryLogin(employeeNumber, password)
    if (existing?.token) {
        return existing.token
    }
    await requestActivation(employeeNumber)
    const mail = await waitForMail(email, 'Activación')
    await activateAccount(extractActivationToken(mail), password)
    const activated = await tryLogin(employeeNumber, password)
    if (!activated?.token) {
        throw new Error(`No se pudo iniciar sesión como ${employeeNumber} tras activar la cuenta`)
    }
    return activated.token
}

const createEmployee = async (adminToken: string, role: 'USER' | 'ADMIN') => {
    for (let attempt = 0; attempt < 5; attempt++) {
        const employeeNumber = String(100000 + Math.floor(Math.random() * 900000))
        const email = `e2e-${employeeNumber}@example.com`
        const response = await fetch(`${API_URL}/api/users`, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                Authorization: `Bearer ${adminToken}`,
            },
            body: JSON.stringify({
                employeeNumber,
                email,
                firstName: 'E2E',
                lastName: 'Employee',
                systemRole: role,
            }),
        })
        if (response.ok) {
            const text = await response.text()
            const envelope = JSON.parse(text) as ApiEnvelope<UserData>
            return {employeeNumber, email, user: envelope.data}
        }
        if (response.status !== 400 && response.status !== 409) {
            const text = await response.text()
            throw new Error(`No se pudo crear el empleado E2E -> ${response.status}: ${text}`)
        }
    }
    throw new Error('No se pudo crear un empleado E2E único tras varios intentos')
}

const createProject = async (adminToken: string): Promise<ProjectData> => {
    const suffix = Date.now()
    return api<ProjectData>('/api/projects', {
        method: 'POST',
        headers: {Authorization: `Bearer ${adminToken}`},
        body: JSON.stringify({
            code: `E2E-${suffix}`,
            name: `E2E Project ${suffix}`,
            description: 'Proyecto creado para los tests E2E',
        }),
    })
}

export default async function globalSetup() {
    await waitForHttp(`${API_URL}/actuator/health`, 'backend')
    await waitForHttp(`${MAILDEV_URL}/`, 'Maildev')
    await fetch(`${MAILDEV_URL}/email/all`, {method: 'DELETE'}).catch(() => null)

    const adminToken = await loginOrActivate(ADMIN_EMPLOYEE, ADMIN_EMAIL, ADMIN_PASSWORD)

    const activeEmployee = await createEmployee(adminToken, 'USER')
    const employeeToken = await loginOrActivate(
        activeEmployee.employeeNumber,
        activeEmployee.email,
        USER_PASSWORD,
    )

    const pendingEmployee = await createEmployee(adminToken, 'USER')
    await requestActivation(pendingEmployee.employeeNumber)
    const pendingMail = await waitForMail(pendingEmployee.email, 'Activación')
    const pendingToken = extractActivationToken(pendingMail)

    const project = await createProject(adminToken)

    const fixtures: E2EFixtures = {
        admin: {
            employeeNumber: ADMIN_EMPLOYEE,
            password: ADMIN_PASSWORD,
            token: adminToken,
        },
        employee: {
            id: activeEmployee.user.id,
            employeeNumber: activeEmployee.employeeNumber,
            fullName: activeEmployee.user.fullName,
            password: USER_PASSWORD,
            token: employeeToken,
        },
        pendingEmployee: {
            employeeNumber: pendingEmployee.employeeNumber,
            password: USER_PASSWORD,
            activationToken: pendingToken,
        },
        project: {
            id: project.id,
            code: project.code,
            name: project.name,
        },
    }

    mkdirSync(dirname(FIXTURES_PATH), {recursive: true})
    writeFileSync(FIXTURES_PATH, `${JSON.stringify(fixtures, null, 2)}\n`)
}
