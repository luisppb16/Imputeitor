import {readFileSync} from 'node:fs'
import {join} from 'node:path'

export type E2EFixtures = {
    admin: {
        employeeNumber: string
        password: string
        token: string
    }
    employee: {
        id: string
        employeeNumber: string
        fullName: string
        password: string
        token: string
    }
    pendingEmployee: {
        employeeNumber: string
        password: string
        activationToken: string
    }
    project: {
        id: string
        code: string
        name: string
    }
}

export const FIXTURES_PATH = join(process.cwd(), 'e2e', '.auth', 'fixtures.json')

export const readFixtures = (): E2EFixtures =>
    JSON.parse(readFileSync(FIXTURES_PATH, 'utf8')) as E2EFixtures
