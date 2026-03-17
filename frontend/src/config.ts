const defaultHost = import.meta.env.VITE_LOCALHOST ?? '192.168.1.30';

export const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL ?? `http://${defaultHost}:8080`;

