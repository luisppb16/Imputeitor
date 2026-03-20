/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

const defaultHost = import.meta.env.VITE_LOCALHOST ?? 'localhost';

export const API_BASE_URL =
    import.meta.env.VITE_API_BASE_URL ?? `http://${defaultHost}:8080`;

