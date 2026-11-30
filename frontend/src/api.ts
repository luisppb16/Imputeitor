/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

import {API_BASE_URL} from './config';
import type {ApiResponse} from './types';

type Method = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';

function extractMessage(text: string): string {
    try {
        const parsed = JSON.parse(text) as { message?: string };
        if (typeof parsed.message === 'string' && parsed.message.trim().length > 0) {
            return parsed.message;
        }
    } catch {
        return text;
    }
    return text;
}

function notifyUnauthorized(message?: string) {
    window.dispatchEvent(new CustomEvent('unauthorized', {detail: message}));
}

async function fetchOrThrow(
    path: string,
    init: RequestInit,
    token?: string,
    activationAware = false,
): Promise<Response> {
    const response = await fetch(`${API_BASE_URL}${path}`, init);
    if (response.ok) {
        return response;
    }

    const text = await response.text();
    const message = extractMessage(text);
    if (response.status === 401 && token) {
        notifyUnauthorized();
    }
    if (activationAware && response.status === 403 && message.toLowerCase().includes('activar')) {
        notifyUnauthorized(message);
    }
    throw new Error(message || `HTTP ${response.status}`);
}

export async function apiRequest<T>(
    path: string,
    method: Method,
    token?: string,
    body?: unknown,
): Promise<T> {
    const response = await fetchOrThrow(
        path,
        {
            method,
            headers: {
                'Content-Type': 'application/json',
                ...(token ? {Authorization: `Bearer ${token}`} : {}),
            },
            ...(body ? {body: JSON.stringify(body)} : {}),
        },
        token,
        true,
    );

    const json = (await response.json()) as ApiResponse<T>;
    if (!json.success) {
        throw new Error(json.message ?? 'Error de API');
    }

    return json.data;
}

export async function apiDownload(path: string, token: string, body: unknown): Promise<Blob> {
    const response = await fetchOrThrow(
        path,
        {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                Authorization: `Bearer ${token}`,
            },
            body: JSON.stringify(body),
        },
        token,
        true,
    );

    return response.blob();
}

export async function apiUpload<T>(path: string, token: string, formData: FormData): Promise<T> {
    const response = await fetchOrThrow(
        path,
        {
            method: 'POST',
            headers: {
                Authorization: `Bearer ${token}`,
            },
            body: formData,
        },
        token,
    );

    const json = (await response.json()) as ApiResponse<T>;
    if (!json.success) {
        throw new Error(json.message ?? 'Error de API');
    }

    return json.data;
}
