/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

import type {FormEvent} from 'react';
import {useState} from 'react';
import {apiRequest} from '../api';
import type {ProjectDto, TimeEntryDto, UpdateTimeEntryRequest} from '../types';
import {errorMessage, projectLabel} from '../utils';

type Props = Readonly<{
    token: string;
    entry: TimeEntryDto;
    projects: ProjectDto[];
    isAdmin: boolean;
    onClose: () => void;
    onSaved: (message: string) => void;
    onError: (message: string) => void;
}>;

export function EntryEditorDialog({
                                      token,
                                      entry,
                                      projects,
                                      isAdmin,
                                      onClose,
                                      onSaved,
                                      onError,
                                  }: Props) {
    const [hours, setHours] = useState(String(entry.hours));
    const [notes, setNotes] = useState(entry.notes ?? '');
    const [entryDate, setEntryDate] = useState(entry.entryDate);
    const [projectId, setProjectId] = useState(entry.projectId);
    const [reason, setReason] = useState('');
    const [deleteMode, setDeleteMode] = useState(false);
    const [loading, setLoading] = useState(false);

    const availableProjects = projects.filter(
        (project) => project.active || project.id === entry.projectId,
    );

    async function save(event: FormEvent) {
        event.preventDefault();
        onError('');

        if (isAdmin && reason.trim().length === 0) {
            onError('El motivo es obligatorio para modificar una imputación');
            return;
        }

        const payload: UpdateTimeEntryRequest = {
            hours: Number(hours),
            notes,
            entryDate,
            projectId,
            ...(isAdmin ? {reason: reason.trim()} : {}),
        };

        setLoading(true);
        try {
            await apiRequest<TimeEntryDto>(`/api/time-entries/${entry.id}`, 'PUT', token, payload);
            onSaved('Imputación actualizada');
            onClose();
        } catch (err) {
            onError(errorMessage(err, 'No se pudo actualizar la imputación'));
        } finally {
            setLoading(false);
        }
    }

    async function remove() {
        onError('');

        if (isAdmin && reason.trim().length === 0) {
            onError('El motivo es obligatorio para eliminar una imputación');
            return;
        }

        const query = isAdmin && reason.trim() ? `?reason=${encodeURIComponent(reason.trim())}` : '';

        setLoading(true);
        try {
            await apiRequest<void>(`/api/time-entries/${entry.id}${query}`, 'DELETE', token);
            onSaved('Imputación eliminada');
            onClose();
        } catch (err) {
            onError(errorMessage(err, 'No se pudo eliminar la imputación'));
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
                aria-label="Editar imputación"
                data-testid="entry-editor-dialog"
            >
                <div className="panel-head">
                    <div>
                        <span className="eyebrow">Edición</span>
                        <h2 className="panel-title">Imputación del {entry.entryDate}</h2>
                        <p className="panel-description">
                            {isAdmin
                                ? 'Los cambios del administrador requieren motivo y quedan auditados.'
                                : 'Puedes modificar mientras la imputación esté pendiente o rechazada.'}
                        </p>
                    </div>
                </div>

                <form className="form-grid" onSubmit={save}>
                    <div className="form-grid grid-3">
                        <label className="field">
                            <span>Proyecto</span>
                            <select value={projectId} onChange={(event) => setProjectId(event.target.value)} required>
                                {availableProjects.map((project) => (
                                    <option key={project.id} value={project.id}>
                                        {projectLabel(project)}
                                    </option>
                                ))}
                                {availableProjects.some((project) => project.id === entry.projectId) ? null : (
                                    <option value={entry.projectId}>{entry.projectId}</option>
                                )}
                            </select>
                        </label>

                        <label className="field">
                            <span>Fecha</span>
                            <input
                                type="date"
                                value={entryDate}
                                onChange={(event) => setEntryDate(event.target.value)}
                                required
                            />
                        </label>

                        <label className="field">
                            <span>Horas</span>
                            <input
                                type="number"
                                min="0.01"
                                step="any"
                                value={hours}
                                onChange={(event) => setHours(event.target.value)}
                                required
                            />
                        </label>
                    </div>

                    <label className="field">
                        <span>Notas</span>
                        <input value={notes} onChange={(event) => setNotes(event.target.value)}/>
                    </label>

                    {isAdmin ? (
                        <label className="field">
                            <span>Motivo</span>
                            <textarea
                                data-testid="entry-editor-reason"
                                value={reason}
                                onChange={(event) => setReason(event.target.value)}
                                rows={2}
                                maxLength={500}
                                required
                            />
                        </label>
                    ) : null}

                    {deleteMode ? (
                        <div className="inline-message error-tone">
                            ¿Eliminar esta imputación? La acción no se puede deshacer.
                            <div className="inline-actions">
                                <button type="button" className="ghost" onClick={() => setDeleteMode(false)}>
                                    Cancelar borrado
                                </button>
                                <button type="button" className="danger" data-testid="entry-editor-confirm-delete"
                                        onClick={() => void remove()} disabled={loading}>
                                    Confirmar eliminación
                                </button>
                            </div>
                        </div>
                    ) : null}

                    <div className="inline-actions modal-actions">
                        <button type="button" className="ghost" onClick={onClose}>
                            Cerrar
                        </button>
                        {!deleteMode ? (
                            <button type="button" className="danger" data-testid="entry-editor-delete"
                                    onClick={() => setDeleteMode(true)}>
                                Eliminar
                            </button>
                        ) : null}
                        <button type="submit" data-testid="entry-editor-save" disabled={loading}>
                            {loading ? 'Guardando...' : 'Guardar cambios'}
                        </button>
                    </div>
                </form>
            </section>
        </div>
    );
}
