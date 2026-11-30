/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

import {useState} from 'react';

type Props = Readonly<{
    title: string;
    description: string;
    confirmLabel: string;
    onCancel: () => void;
    onConfirm: (reason: string) => void;
}>;

export function ReasonDialog({title, description, confirmLabel, onCancel, onConfirm}: Props) {
    const [reason, setReason] = useState('');

    return (
        <div className="modal-backdrop">
            <section
                className="panel modal-card"
                role="dialog"
                aria-modal="true"
                aria-label={title}
                data-testid="reason-dialog"
            >
                <div className="panel-head">
                    <div>
                        <span className="eyebrow">Motivo requerido</span>
                        <h2 className="panel-title">{title}</h2>
                        <p className="panel-description">{description}</p>
                    </div>
                </div>

                <label className="field">
                    <span>Motivo</span>
                    <textarea
                        data-testid="reason-input"
                        value={reason}
                        onChange={(event) => setReason(event.target.value)}
                        rows={3}
                        maxLength={500}
                        required
                    />
                </label>

                <div className="inline-actions modal-actions">
                    <button type="button" className="ghost" data-testid="reason-cancel"
                            onClick={onCancel}>
                        Cancelar
                    </button>
                    <button
                        type="button"
                        data-testid="reason-confirm"
                        disabled={reason.trim().length === 0}
                        onClick={() => onConfirm(reason.trim())}
                    >
                        {confirmLabel}
                    </button>
                </div>
            </section>
        </div>
    );
}
