import {describe, expect, it} from 'vitest'
import type {ProjectDto, UserDto} from './types'
import {
    buildProjectLabels,
    buildUserLabels,
    errorMessage,
    projectLabel,
    TIME_ENTRY_STATUS_LABELS,
    userLabel,
    validateNewPassword,
} from './utils'

const user = (overrides: Partial<UserDto> = {}): UserDto => ({
    id: 'user-1',
    employeeNumber: '000123',
    email: 'ana@example.com',
    firstName: 'Ana',
    lastName: 'López',
    fullName: 'Ana López',
    systemRole: 'USER',
    firstLogin: false,
    active: true,
    ...overrides,
})

const project = (overrides: Partial<ProjectDto> = {}): ProjectDto => ({
    id: 'project-1',
    code: 'PRJ-001',
    name: 'Proyecto Alfa',
    description: 'Proyecto de prueba',
    active: true,
    ...overrides,
})

describe('errorMessage', () => {
    it('should return the message of an Error', () => {
        expect(errorMessage(new Error('fallo de red'), 'alternativo')).toBe('fallo de red')
    })

    it('should return the fallback for unknown values', () => {
        expect(errorMessage('texto', 'alternativo')).toBe('alternativo')
        expect(errorMessage(undefined, 'alternativo')).toBe('alternativo')
    })
})

describe('validateNewPassword', () => {
    it('should reject passwords shorter than eight characters', () => {
        expect(validateNewPassword('1234567', '1234567')).toBe(
            'La contraseña debe tener al menos 8 caracteres',
        )
    })

    it('should reject mismatched passwords', () => {
        expect(validateNewPassword('12345678', '87654321')).toBe('Las contraseñas no coinciden')
    })

    it('should accept a valid password', () => {
        expect(validateNewPassword('12345678', '12345678')).toBeNull()
    })

    it('should accept the exact eight-character boundary', () => {
        expect(validateNewPassword('abcdefgh', 'abcdefgh')).toBeNull()
    })
})

describe('labels', () => {
    it('should format a user label with employee number and full name', () => {
        expect(userLabel(user())).toBe('000123 · Ana López')
    })

    it('should format a project label with name and code', () => {
        expect(projectLabel(project())).toBe('Proyecto Alfa (PRJ-001)')
    })

    it('should build a map of user labels by id', () => {
        const labels = buildUserLabels([
            user(),
            user({id: 'user-2', employeeNumber: '000124', fullName: 'Luis Pérez'}),
        ])

        expect(labels.get('user-1')).toBe('000123 · Ana López')
        expect(labels.get('user-2')).toBe('000124 · Luis Pérez')
    })

    it('should build a map of project labels by id', () => {
        const labels = buildProjectLabels([
            project(),
            project({id: 'project-2', code: 'PRJ-002', name: 'Proyecto Beta'}),
        ])

        expect(labels.get('project-1')).toBe('Proyecto Alfa (PRJ-001)')
        expect(labels.get('project-2')).toBe('Proyecto Beta (PRJ-002)')
    })
})

describe('TIME_ENTRY_STATUS_LABELS', () => {
    it('should define a label for every status', () => {
        expect(TIME_ENTRY_STATUS_LABELS).toEqual({
            PENDING: 'Pendiente',
            APPROVED: 'Aprobada',
            REJECTED: 'Rechazada',
            CLOSED: 'Cerrada',
        })
    })
})
