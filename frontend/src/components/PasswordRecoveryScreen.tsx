/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

import type {FormEvent} from 'react';
import {useState} from 'react';
import {apiRequest} from '../api';
import type {ForgotPasswordRequest, ResetPasswordRequest} from '../types';
import {errorMessage, validateNewPassword} from '../utils';

type Props = Readonly<{
    mode: 'forgot' | 'reset' | 'activate-request';
    resetToken?: string;
    onCancel: () => void;
    onDone: (message: string) => void;
    onError: (message: string) => void;
}>;

export function PasswordRecoveryScreen({mode, resetToken, onCancel, onDone, onError}: Props) {
    const [employeeNumber, setEmployeeNumber] = useState('');
    const [newPassword, setNewPassword] = useState('');
    const [confirmation, setConfirmation] = useState('');
    const [loading, setLoading] = useState(false);

    const isActivationRequest = mode === 'activate-request';

    async function submitEmployeeRequest(event: FormEvent) {
        event.preventDefault();
        onError('');
        const endpoint = isActivationRequest
            ? '/api/auth/activation/resend'
            : '/api/auth/forgot-password';
        const payload: ForgotPasswordRequest = {employeeNumber};

        setLoading(true);
        try {
            await apiRequest<void>(endpoint, 'POST', undefined, payload);
            onDone(
                isActivationRequest
                    ? 'Si la cuenta requiere activación, enviaremos un enlace al correo registrado. Si el correo no es correcto, contacta con administración.'
                    : 'Si el usuario existe, se enviará un email con instrucciones.',
            );
        } catch (err) {
            onError(
                errorMessage(
                    err,
                    isActivationRequest
                        ? 'No se pudo solicitar la activación'
                        : 'No se pudo solicitar el cambio',
                ),
            );
        } finally {
            setLoading(false);
        }
    }

    async function submitReset(event: FormEvent) {
        event.preventDefault();
        onError('');

        if (!resetToken) {
            onError('El enlace no contiene un token válido');
            return;
        }
        const validationError = validateNewPassword(newPassword, confirmation);
        if (validationError) {
            onError(validationError);
            return;
        }

        const payload: ResetPasswordRequest = {token: resetToken, newPassword};

        setLoading(true);
        try {
            await apiRequest<void>('/api/auth/reset-password', 'POST', undefined, payload);
            onDone('Contraseña restablecida. Ya puedes iniciar sesión.');
        } catch (err) {
            onError(errorMessage(err, 'No se pudo restablecer la contraseña'));
        } finally {
            setLoading(false);
        }
    }

    const title = isActivationRequest
        ? 'Primer acceso'
        : mode === 'forgot'
            ? 'Recuperar acceso'
            : 'Nueva contraseña';
    const description = isActivationRequest
        ? 'Indica tu número de empleado y enviaremos el enlace de activación al correo registrado.'
        : mode === 'forgot'
            ? 'Indica tu número de empleado y te enviaremos un enlace.'
            : 'Define una contraseña nueva para tu cuenta.';

    return (
        <section className="panel auth-card">
            <div className="auth-card-head">
                <div>
                    <span className="eyebrow">
                        {isActivationRequest ? 'Activación' : 'Recuperación'}
                    </span>
                    <h2 className="panel-title">{title}</h2>
                    <p className="panel-description">{description}</p>
                </div>
            </div>

            {mode === 'reset' ? (
                <form className="form-grid" onSubmit={submitReset}>
                    <label className="field">
                        <span>Nueva contraseña</span>
                        <input
                            data-testid="recovery-new-password"
                            type="password"
                            value={newPassword}
                            onChange={(event) => setNewPassword(event.target.value)}
                            minLength={8}
                            required
                        />
                    </label>

                    <label className="field">
                        <span>Repite la contraseña</span>
                        <input
                            data-testid="recovery-confirmation"
                            type="password"
                            value={confirmation}
                            onChange={(event) => setConfirmation(event.target.value)}
                            minLength={8}
                            required
                        />
                    </label>

                    <div className="inline-actions">
                        <button type="submit" data-testid="recovery-submit" disabled={loading}>
                            {loading ? 'Guardando...' : 'Restablecer contraseña'}
                        </button>
                        <button type="button" className="ghost" onClick={onCancel}>
                            Volver al acceso
                        </button>
                    </div>
                </form>
            ) : (
                <form className="form-grid" onSubmit={submitEmployeeRequest}>
                    <label className="field">
                        <span>Número de empleado</span>
                        <input
                            data-testid="recovery-employee-number"
                            value={employeeNumber}
                            onChange={(event) => setEmployeeNumber(event.target.value)}
                            pattern="[0-9]{6}"
                            maxLength={6}
                            placeholder="Ej: 000123"
                            required
                        />
                    </label>

                    {isActivationRequest ? (
                        <p className="panel-description">
                            Si el correo configurado no es correcto, contacta con administración.
                        </p>
                    ) : null}

                    <div className="inline-actions">
                        <button type="submit" data-testid="recovery-submit" disabled={loading}>
                            {loading
                                ? 'Enviando...'
                                : isActivationRequest
                                    ? 'Enviar enlace de activación'
                                    : 'Enviar instrucciones'}
                        </button>
                        <button type="button" className="ghost" onClick={onCancel}>
                            Volver al acceso
                        </button>
                    </div>
                </form>
            )}
        </section>
    );
}
