#!/usr/bin/env node

const API_URL = process.env.API_URL ?? 'http://localhost:8080'
const FRONTEND_URL = process.env.FRONTEND_URL ?? 'http://localhost:3000'
const EMPLOYEE = process.env.SMOKE_EMPLOYEE
const PASSWORD = process.env.SMOKE_PASSWORD
const ADMIN_EMPLOYEE = process.env.SMOKE_ADMIN_EMPLOYEE
const ADMIN_PASSWORD = process.env.SMOKE_ADMIN_PASSWORD

const results = []

const check = async (name, action) => {
    try {
        await action()
        results.push({name, status: 'PASS'})
    } catch (error) {
        results.push({
            name,
            status: 'FAIL',
            detail: error instanceof Error ? error.message : String(error),
        })
    }
}

const skip = (name, reason) => {
    results.push({name, status: 'SKIP', detail: reason})
}

const login = async (employeeNumber, password) => {
    const response = await fetch(`${API_URL}/api/auth/login`, {
        method: 'POST',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({employeeNumber, password}),
    })
    const text = await response.text()
    if (!response.ok) {
        throw new Error(`HTTP ${response.status}: ${text}`)
    }
    const envelope = JSON.parse(text)
    if (!envelope.success || !envelope.data?.token) {
        throw new Error(`sin token (${envelope.message ?? 'respuesta sin mensaje'})`)
    }
    return envelope.data
}

const exportReport = async (token, format, signature) => {
    const today = new Date().toISOString().slice(0, 10)
    const response = await fetch(
        `${API_URL}/api/reports/export?from=${today}&to=${today}&format=${format}`,
        {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                Authorization: `Bearer ${token}`,
            },
            body: JSON.stringify({
                imputaciones: true,
                usuarios: true,
                proyectos: true,
                auditoria: false,
            }),
        },
    )
    if (!response.ok) {
        throw new Error(`HTTP ${response.status}`)
    }
    const bytes = Buffer.from(await response.arrayBuffer())
    const prefix = bytes.subarray(0, signature.length).toString()
    if (prefix !== signature) {
        throw new Error(`firma "${prefix}" en lugar de "${signature}"`)
    }
}

await check('health del backend', async () => {
    const response = await fetch(`${API_URL}/actuator/health`)
    if (!response.ok) {
        throw new Error(`HTTP ${response.status}`)
    }
    const body = await response.json()
    if (body.status !== 'UP') {
        throw new Error(`estado ${body.status}`)
    }
})

await check('frontend', async () => {
    const response = await fetch(FRONTEND_URL)
    if (!response.ok) {
        throw new Error(`HTTP ${response.status}`)
    }
    const html = await response.text()
    if (!html.includes('Imputeitor')) {
        throw new Error('el HTML no contiene el título de Imputeitor')
    }
})

await check('API sin token responde 401', async () => {
    const response = await fetch(`${API_URL}/api/users`)
    if (response.status !== 401) {
        throw new Error(`HTTP ${response.status}`)
    }
})

let employeeSession = null
if (!EMPLOYEE || !PASSWORD) {
    skip('login de empleado', 'SMOKE_EMPLOYEE/SMOKE_PASSWORD no configurados')
} else {
    await check('login de empleado y /me', async () => {
        employeeSession = await login(EMPLOYEE, PASSWORD)
        const response = await fetch(`${API_URL}/api/auth/me`, {
            headers: {Authorization: `Bearer ${employeeSession.token}`},
        })
        if (!response.ok) {
            throw new Error(`/me HTTP ${response.status}`)
        }
        const envelope = await response.json()
        if (envelope.data?.employeeNumber !== EMPLOYEE) {
            throw new Error('empleado inesperado en /me')
        }
    })
}

if (employeeSession?.user?.systemRole === 'USER') {
    await check('empleado no accede a administración', async () => {
        const response = await fetch(`${API_URL}/api/users`, {
            headers: {Authorization: `Bearer ${employeeSession.token}`},
        })
        if (response.status !== 403) {
            throw new Error(`HTTP ${response.status}`)
        }
    })
} else if (employeeSession) {
    skip('empleado no accede a administración', 'la cuenta de smoke es ADMIN')
}

let adminSession = null
if (!ADMIN_EMPLOYEE || !ADMIN_PASSWORD) {
    skip('login de administración', 'SMOKE_ADMIN_EMPLOYEE/SMOKE_ADMIN_PASSWORD no configurados')
} else {
    await check('login de administración', async () => {
        adminSession = await login(ADMIN_EMPLOYEE, ADMIN_PASSWORD)
    })
}

if (adminSession) {
    await check('exportación XLSX', async () => {
        await exportReport(adminSession.token, 'xlsx', 'PK')
    })
    await check('exportación PDF', async () => {
        await exportReport(adminSession.token, 'pdf', '%PDF')
    })
} else {
    skip('exportación XLSX', 'sin sesión de administración')
    skip('exportación PDF', 'sin sesión de administración')
}

for (const result of results) {
    const detail = result.detail ? ` - ${result.detail}` : ''
    console.log(`${result.status} ${result.name}${detail}`)
}

const failures = results.filter((result) => result.status !== 'PASS').length
if (failures > 0) {
    console.error(`${failures} comprobación(es) no superadas`)
    process.exitCode = 1
} else {
    console.log('Smoke OK')
}
