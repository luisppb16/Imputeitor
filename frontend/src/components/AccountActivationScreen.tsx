/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

import type {FormEvent} from 'react';
import {useState} from 'react';
import {apiRequest} from '../api';
import type {ActivateAccountRequest} from '../types';
import {errorMessage, validateNewPassword} from '../utils';

type Props = Readonly<{
    activationToken: string;
    onCancel: () => void;
    onDone: (message: string) => void;
    onError: (message: string) => void;
}>;

export function AccountActivationScreen({activationToken, onCancel, onDone, onError}: Props) {
    const [newPassword, setNewPassword] = useState('');
    const [confirmation, setConfirmation] = useState('');
    const [loading, setLoading] = useState(false);

    async function submit(event: FormEvent) {
        event.preventDefault();
        onError('');

        const validationError = validateNewPassword(newPassword, confirmation);
        if (validationError) {
            onError(validationError);
            return;
        }

        const payload: ActivateAccountRequest = {token: activationToken, newPassword};

        setLoading(true);
        try {
            await apiRequest<void>('/api/auth/activate', 'POST', undefined, payload);
            onDone('Cuenta activada. Ya puedes iniciar sesión con tu nueva contraseña.');
        } catch (err) {
            onError(errorMessage(err, 'No se pudo activar la cuenta'));
        } finally {
            setLoading(false);
        }
    }

    return (
        <section className="panel auth-card">
            <div className="auth-card-head">
                <div>
                    <span className="eyebrow">Activación</span>
                    <h2 className="panel-title">Define tu contraseña</h2>
                    <p className="panel-description">
                        Completa la activación para poder acceder al sistema.
                    </p>
                </div>
            </div>

            <form className="form-grid" onSubmit={submit}>
                <label className="field">
                    <span>Nueva contraseña</span>
                    <input
                        data-testid="activation-new-password"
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
                        data-testid="activation-confirmation"
                        type="password"
                        value={confirmation}
                        onChange={(event) => setConfirmation(event.target.value)}
                        minLength={8}
                        required
                    />
                </label>

                <div className="inline-actions">
                    <button type="submit" data-testid="activation-submit" disabled={loading}>
                        {loading ? 'Activando...' : 'Activar cuenta'}
                    </button>
                    <button type="button" className="ghost" onClick={onCancel}>
                        Volver al acceso
                    </button>
                </div>
            </form>
        </section>
    );
}
