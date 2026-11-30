import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {apiDownload, apiRequest, apiUpload} from './api'

const jsonResponse = (body: unknown, status = 200) =>
    new Response(JSON.stringify(body), {
        status,
        headers: {'Content-Type': 'application/json'},
    })

const listenToUnauthorized = () => {
    const listener = vi.fn()
    window.addEventListener('unauthorized', listener)
    return listener
}

describe('apiRequest', () => {
    const fetchMock = vi.fn()

    beforeEach(() => {
        vi.stubGlobal('fetch', fetchMock)
    })

    afterEach(() => {
        vi.unstubAllGlobals()
        vi.restoreAllMocks()
    })

    it('should return the data and send the bearer token', async () => {
        fetchMock.mockResolvedValueOnce(jsonResponse({success: true, data: {id: 'entry-1'}}))

        const result = await apiRequest<{ id: string }>('/api/entries', 'GET', 'token-1')

        expect(result).toEqual({id: 'entry-1'})
        expect(fetchMock).toHaveBeenCalledWith(
            '/api/entries',
            expect.objectContaining({
                method: 'GET',
                headers: expect.objectContaining({Authorization: 'Bearer token-1'}),
            }),
        )
    })

    it('should throw the API message when success is false', async () => {
        fetchMock.mockResolvedValueOnce(
            jsonResponse({success: false, message: 'No se pudo guardar'}, 400),
        )

        await expect(apiRequest('/api/entries', 'POST', 'token-1', {hours: 1})).rejects.toThrow(
            'No se pudo guardar',
        )
    })

    it('should throw the response text for a non JSON error', async () => {
        fetchMock.mockResolvedValueOnce(new Response('fallo interno', {status: 500}))

        await expect(apiRequest('/api/entries', 'GET')).rejects.toThrow('fallo interno')
    })

    it('should notify unauthorized on a 401 when a token was sent', async () => {
        const listener = listenToUnauthorized()
        fetchMock.mockResolvedValueOnce(new Response('', {status: 401}))

        await expect(apiRequest('/api/entries', 'GET', 'expired-token')).rejects.toThrow(
            'HTTP 401',
        )

        expect(listener).toHaveBeenCalledTimes(1)
        window.removeEventListener('unauthorized', listener)
    })

    it('should not notify unauthorized on a 401 without a token', async () => {
        const listener = listenToUnauthorized()
        fetchMock.mockResolvedValueOnce(new Response('', {status: 401}))

        await expect(apiRequest('/api/entries', 'GET')).rejects.toThrow('HTTP 401')

        expect(listener).not.toHaveBeenCalled()
        window.removeEventListener('unauthorized', listener)
    })

    it('should notify unauthorized on a 403 that asks to activate the account', async () => {
        const listener = listenToUnauthorized()
        fetchMock.mockResolvedValueOnce(
            jsonResponse({message: 'Debes activar tu cuenta para continuar'}, 403),
        )

        await expect(apiRequest('/api/entries', 'GET', 'pending-token')).rejects.toThrow(
            'Debes activar tu cuenta para continuar',
        )

        expect(listener).toHaveBeenCalledTimes(1)
        window.removeEventListener('unauthorized', listener)
    })
})

describe('apiDownload', () => {
    const fetchMock = vi.fn()

    beforeEach(() => {
        vi.stubGlobal('fetch', fetchMock)
    })

    afterEach(() => {
        vi.unstubAllGlobals()
        vi.restoreAllMocks()
    })

    it('should post the body with the bearer token and return a blob', async () => {
        fetchMock.mockResolvedValueOnce(new Response('PK', {status: 200}))

        const result = await apiDownload('/api/reports/export', 'admin-token', {sections: {}})

        expect(await result.text()).toBe('PK')
        expect(fetchMock).toHaveBeenCalledWith(
            '/api/reports/export',
            expect.objectContaining({
                method: 'POST',
                headers: expect.objectContaining({Authorization: 'Bearer admin-token'}),
                body: JSON.stringify({sections: {}}),
            }),
        )
    })
})

describe('apiUpload', () => {
    const fetchMock = vi.fn()

    beforeEach(() => {
        vi.stubGlobal('fetch', fetchMock)
    })

    afterEach(() => {
        vi.unstubAllGlobals()
        vi.restoreAllMocks()
    })

    it('should post form data without a JSON content type and return the data', async () => {
        fetchMock.mockResolvedValueOnce(jsonResponse({success: true, data: {created: 1}}))
        const formData = new FormData()
        formData.append('file', new Blob(['employeeNumber,email']), 'users.csv')

        const result = await apiUpload<{ created: number }>(
            '/api/users/bulk-import',
            'admin-token',
            formData,
        )

        expect(result).toEqual({created: 1})
        const firstCall = fetchMock.mock.calls[0] as [string, RequestInit]
        expect(firstCall[0]).toBe('/api/users/bulk-import')
        expect(firstCall[1].headers).toEqual({Authorization: 'Bearer admin-token'})
        expect(firstCall[1].body).toBe(formData)
    })
})
