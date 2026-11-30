/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

import type {FormEvent} from 'react';
import {useState} from 'react';
import {apiRequest} from '../api';
import type {ChangePasswordRequest} from '../types';
import {errorMessage, validateNewPassword} from '../utils';

type Props = Readonly<{
    token: string;
    onClose: () => void;
    onDone: (message: string) => void;
    onError: (message: string) => void;
}>;

export function ChangePasswordDialog({token, onClose, onDone, onError}: Props) {
    const [currentPassword, setCurrentPassword] = useState('');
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

        const payload: ChangePasswordRequest = {currentPassword, newPassword};

        setLoading(true);
        try {
            await apiRequest<void>('/api/auth/change-password', 'POST', token, payload);
            onDone('Contraseña actualizada');
            onClose();
        } catch (err) {
            onError(errorMessage(err, 'No se pudo cambiar la contraseña'));
        } finally {
            setLoading(false);
        }
    }

    return (
        <div className="modal-backdrop">
            <section
                className="panel modal-card"
                role="dialog"
                aria-modal="true"
                aria-label="Cambiar contraseña"
                data-testid="change-password-dialog"
            >
                <div className="panel-head">
                    <div>
                        <span className="eyebrow">Seguridad</span>
                        <h2 className="panel-title">Cambiar contraseña</h2>
                        <p className="panel-description">Confirma tu contraseña actual para cambiarla.</p>
                    </div>
                </div>

                <form className="form-grid" onSubmit={submit}>
                    <label className="field">
                        <span>Contraseña actual</span>
                        <input
                            data-testid="change-password-current"
                            type="password"
                            value={currentPassword}
                            onChange={(event) => setCurrentPassword(event.target.value)}
                            required
                        />
                    </label>

                    <label className="field">
                        <span>Nueva contraseña</span>
                        <input
                            data-testid="change-password-new"
                            type="password"
                            value={newPassword}
                            onChange={(event) => setNewPassword(event.target.value)}
                            minLength={8}
                            required
                        />
                    </label>

                    <label className="field">
                        <span>Repite la nueva contraseña</span>
                        <input
                            data-testid="change-password-confirmation"
                            type="password"
                            value={confirmation}
                            onChange={(event) => setConfirmation(event.target.value)}
                            minLength={8}
                            required
                        />
                    </label>

                    <div className="inline-actions modal-actions">
                        <button type="button" className="ghost" data-testid="change-password-cancel"
                                onClick={onClose}>
                            Cancelar
                        </button>
                        <button type="submit" data-testid="change-password-submit" disabled={loading}>
                            {loading ? 'Guardando...' : 'Cambiar contraseña'}
                        </button>
                    </div>
                </form>
            </section>
        </div>
    );
}
