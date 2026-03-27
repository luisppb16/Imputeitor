/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

import {API_BASE_URL} from './config';
import type {ApiResponse} from './types';

type Method = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';

export async function apiRequest<T>(
    path: string,
    method: Method,
    token?: string,
    body?: unknown,
): Promise<T> {
    const response = await fetch(`${API_BASE_URL}${path}`, {
        method,
        headers: {
            'Content-Type': 'application/json',
            ...(token ? {Authorization: `Bearer ${token}`} : {}),
        },
        ...(body ? {body: JSON.stringify(body)} : {}),
    });

    if (!response.ok) {
        const text = await response.text();
        if (response.status === 401) {
            window.dispatchEvent(new Event('unauthorized'));
            throw new Error('Sesión expirada. Por favor, inicia sesión de nuevo.');
        }
        throw new Error(text || `HTTP ${response.status}`);
    }

    const json = (await response.json()) as ApiResponse<T>;
    if (!json.success) {
        throw new Error(json.message ?? 'Error de API');
    }

    return json.data;
}
