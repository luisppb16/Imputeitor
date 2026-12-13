import {readFileSync} from 'node:fs'
import type {Page} from '@playwright/test'
import {expect, test} from '@playwright/test'
import {readFixtures} from './fixtures'

const fixtures = readFixtures()
const apiUrl = process.env.E2E_API_URL ?? 'http://localhost:8080'

const login = async (page: Page, employeeNumber: string, password: string) => {
    await page.goto('/')
    await page.getByTestId('login-employee-number').fill(employeeNumber)
    await page.getByTestId('login-password').fill(password)
    await page.getByTestId('login-submit').click()
    await expect(page.getByTestId('logout')).toBeVisible()
}

test.describe.serial('flujos críticos', () => {
    test('activa una cuenta desde el enlace del correo y permite entrar', async ({page}) => {
        await page.goto(`/?view=activate&token=${fixtures.pendingEmployee.activationToken}`)
        await expect(page.getByTestId('activation-new-password')).toBeVisible()

        await page.getByTestId('activation-new-password').fill(fixtures.pendingEmployee.password)
        await page.getByTestId('activation-confirmation').fill(fixtures.pendingEmployee.password)
        await page.getByTestId('activation-submit').click()

        await expect(page.getByTestId('login-submit')).toBeVisible()
        await page.getByTestId('login-employee-number').fill(fixtures.pendingEmployee.employeeNumber)
        await page.getByTestId('login-password').fill(fixtures.pendingEmployee.password)
        await page.getByTestId('login-submit').click()

        await expect(page.getByTestId('logout')).toBeVisible()
    })

    test('solicita activación pública sin revelar si la cuenta existe', async ({page}) => {
        await page.goto('/')
        await page.getByTestId('login-activate-request').click()
        await page.getByTestId('recovery-employee-number').fill('999999')
        await page.getByTestId('recovery-submit').click()

        await expect(page.getByTestId('login-info')).toContainText(
            'Si la cuenta requiere activación',
        )
    })

    test('registra una imputación y la aprueba de extremo a extremo', async ({page}) => {
        await login(page, fixtures.employee.employeeNumber, fixtures.employee.password)
        await page.getByTestId('nav-time').click()

        const projectSelect = page.getByTestId('entry-project-0')
        await expect(projectSelect.locator('option', {hasText: fixtures.project.name})).toHaveCount(1)
        await projectSelect.selectOption({
            label: `${fixtures.project.name} (${fixtures.project.code})`,
        })
        await page.getByTestId('entry-hours-0').fill('1')
        await page.getByTestId('entry-save').click()
        await expect(page.getByTestId('toast-info')).toContainText('Se guardaron 1 imputaciones')

        await page.getByTestId('logout').click()
        await login(page, fixtures.admin.employeeNumber, fixtures.admin.password)
        await page.getByTestId('nav-approvals').click()
        await page.getByTestId('approvals-employee').selectOption(fixtures.employee.id)
        await page.getByTestId('approvals-load').click()

        const approvalRow = page
            .locator('[data-testid^="approval-row-"]')
            .filter({hasText: fixtures.project.name})
        await expect(approvalRow).toHaveCount(1)
        await approvalRow.getByRole('checkbox').check()
        await page.getByTestId('approvals-approve').click()
        await expect(page.getByTestId('toast-info')).toContainText('Imputaciones aprobadas')

        await page.getByTestId('logout').click()
        await login(page, fixtures.employee.employeeNumber, fixtures.employee.password)
        await page.getByTestId('nav-time').click()
        await expect(
            page.getByRole('row').filter({hasText: fixtures.project.name}),
        ).toContainText('Aprobada')
    })

    test('exporta XLSX y PDF con firmas válidas', async ({page}) => {
        await login(page, fixtures.admin.employeeNumber, fixtures.admin.password)
        await page.getByTestId('nav-reports').click()

        const xlsxDownloadPromise = page.waitForEvent('download')
        await page.getByTestId('report-download').click()
        const xlsxDownload = await xlsxDownloadPromise
        const xlsxPath = await xlsxDownload.path()
        expect(xlsxPath).not.toBeNull()
        const xlsxBytes = readFileSync(xlsxPath as string)
        expect(xlsxBytes.subarray(0, 2).toString()).toBe('PK')

        await page.getByTestId('report-format-pdf').click()
        const pdfDownloadPromise = page.waitForEvent('download')
        await page.getByTestId('report-download').click()
        const pdfDownload = await pdfDownloadPromise
        const pdfPath = await pdfDownload.path()
        expect(pdfPath).not.toBeNull()
        const pdfBytes = readFileSync(pdfPath as string)
        expect(pdfBytes.subarray(0, 4).toString()).toBe('%PDF')
    })

    test('impide que un empleado acceda a administración', async ({page, request}) => {
        await login(page, fixtures.employee.employeeNumber, fixtures.employee.password)
        await expect(page.getByTestId('nav-approvals')).toHaveCount(0)

        const response = await request.get(`${apiUrl}/api/users`, {
            headers: {Authorization: `Bearer ${fixtures.employee.token}`},
        })
        expect(response.status()).toBe(403)
    })

    test('navega desde el resumen ejecutivo y oculta datos de administración', async ({page}) => {
        await login(page, fixtures.admin.employeeNumber, fixtures.admin.password)

        await page.getByTestId('stat-hours').click()
        await expect(page.getByTestId('entry-project-0')).toBeVisible()

        await page.getByTestId('nav-overview').click()
        await page.getByTestId('stat-projects').click()
        await expect(page.getByTestId('nav-projects')).toHaveClass(/active/)

        await page.getByTestId('nav-overview').click()
        await page.getByTestId('insight-supervision').click()
        await expect(page.getByTestId('nav-audit')).toHaveClass(/active/)

        await page.getByTestId('logout').click()
        await login(page, fixtures.employee.employeeNumber, fixtures.employee.password)

        await expect(page.getByTestId('stat-projects')).toHaveCount(0)
        await expect(page.getByTestId('stat-users-active')).toHaveCount(0)
        await expect(page.getByTestId('stat-users-total')).toHaveCount(0)
        await expect(page.getByTestId('stat-hierarchy')).toHaveCount(0)
        await expect(page.getByTestId('insight-activity')).toHaveCount(0)
        await expect(page.getByTestId('insight-supervision')).toHaveCount(0)

        await page.getByTestId('stat-hours').click()
        await expect(page.getByTestId('entry-project-0')).toBeVisible()
    })
})
