/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

import {useMemo, useState} from 'react';
import {apiRequest} from '../api';
import type {BulkApprovalRequest, ProjectDto, TimeEntryDto, TimeEntryStatus, UserDto} from '../types';
import {buildProjectLabels, buildUserLabels, errorMessage, userLabel} from '../utils';
import {EntryStatusBadge} from './EntryStatusBadge';
import {ReasonDialog} from './ReasonDialog';

type Props = Readonly<{
    token: string;
    users: UserDto[];
    projects: ProjectDto[];
    fromDate: string;
    toDate: string;
    onError: (message: string) => void;
    onInfo: (message: string) => void;
}>;

const approvalMessage = (target: TimeEntryStatus) => {
    switch (target) {
        case 'APPROVED':
            return 'Imputaciones aprobadas';
        case 'REJECTED':
            return 'Imputaciones rechazadas';
        default:
            return 'Imputaciones cerradas';
    }
};

export function ApprovalsPanel({token, users, projects, fromDate, toDate, onError, onInfo}: Props) {
    const [userId, setUserId] = useState('');
    const [reviewStatus, setReviewStatus] = useState<'PENDING' | 'APPROVED'>('PENDING');
    const [from, setFrom] = useState(fromDate);
    const [to, setTo] = useState(toDate);
    const [entries, setEntries] = useState<TimeEntryDto[]>([]);
    const [selected, setSelected] = useState<Set<string>>(new Set());
    const [loading, setLoading] = useState(false);
    const [rejecting, setRejecting] = useState(false);

    const userById = useMemo(() => buildUserLabels(users), [users]);
    const projectById = useMemo(() => buildProjectLabels(projects), [projects]);

    async function load(status = reviewStatus) {
        setLoading(true);
        onError('');
        try {
            const params = new URLSearchParams({from, to, status});
            if (userId) params.set('userIds', userId);
            const data = await apiRequest<TimeEntryDto[]>(
                `/api/time-entries/team?${params.toString()}`,
                'GET',
                token,
            );
            setEntries(data);
            setSelected(new Set());
        } catch (err) {
            onError(errorMessage(err, 'No se pudieron cargar las aprobaciones'));
        } finally {
            setLoading(false);
        }
    }

    async function send(target: TimeEntryStatus, reason?: string) {
        if (selected.size === 0) {
            onError('Selecciona al menos una imputación');
            return;
        }

        const payload: BulkApprovalRequest = {
            entryIds: Array.from(selected),
            status: target as BulkApprovalRequest['status'],
            ...(reason ? {reason} : {}),
        };

        setLoading(true);
        onError('');
        try {
            await apiRequest<TimeEntryDto[]>('/api/time-entries/approval', 'PATCH', token, payload);
            onInfo(approvalMessage(target));
            setRejecting(false);
            await load();
        } catch (err) {
            onError(errorMessage(err, 'No se pudo actualizar la aprobación'));
        } finally {
            setLoading(false);
        }
    }

    function toggle(entryId: string) {
        setSelected((previous) => {
            const next = new Set(previous);
            if (next.has(entryId)) {
                next.delete(entryId);
            } else {
                next.add(entryId);
            }
            return next;
        });
    }

    function selectAll() {
        if (selected.size === entries.length) {
            setSelected(new Set());
            return;
        }
        setSelected(new Set(entries.map((entry) => entry.id)));
    }

    function switchStatus(status: 'PENDING' | 'APPROVED') {
        setReviewStatus(status);
        void load(status);
    }

    return (
        <div className="dashboard-stack">
            <section className="panel">
                <div className="panel-head">
                    <div>
                        <span className="eyebrow">Aprobación</span>
                        <h2 className="panel-title">Revisión de horas</h2>
                        <p className="panel-description">
                            Aprueba, rechaza o cierra las imputaciones del periodo seleccionado.
                        </p>
                    </div>
                </div>

                <div className="filter-bar">
                    <label className="field compact-field">
                        <span>Empleado</span>
                        <select data-testid="approvals-employee" value={userId}
                                onChange={(event) => setUserId(event.target.value)}>
                            <option value="">Todos</option>
                            {users.map((currentUser) => (
                                <option key={currentUser.id} value={currentUser.id}>
                                    {userLabel(currentUser)}
                                </option>
                            ))}
                        </select>
                    </label>

                    <label className="field compact-field">
                        <span>Desde</span>
                        <input type="date" data-testid="approvals-from" value={from}
                               onChange={(event) => setFrom(event.target.value)}/>
                    </label>

                    <label className="field compact-field">
                        <span>Hasta</span>
                        <input type="date" data-testid="approvals-to" value={to}
                               onChange={(event) => setTo(event.target.value)}/>
                    </label>

                    <div className="segmented">
                        <button
                            type="button"
                            data-testid="approvals-status-pending"
                            className={reviewStatus === 'PENDING' ? 'active' : ''}
                            onClick={() => switchStatus('PENDING')}
                        >
                            Pendientes
                        </button>
                        <button
                            type="button"
                            data-testid="approvals-status-approved"
                            className={reviewStatus === 'APPROVED' ? 'active' : ''}
                            onClick={() => switchStatus('APPROVED')}
                        >
                            Aprobadas
                        </button>
                    </div>

                    <button type="button" className="secondary" data-testid="approvals-load"
                            onClick={() => void load()} disabled={loading}>
                        {loading ? 'Cargando...' : 'Consultar'}
                    </button>
                </div>

                <div className="selection-bar">
                    <label className="toggle-inline">
                        <input
                            type="checkbox"
                            data-testid="approvals-select-all"
                            checked={entries.length > 0 && selected.size === entries.length}
                            onChange={selectAll}
                        />
                        <span>{selected.size} seleccionadas</span>
                    </label>

                    {reviewStatus === 'PENDING' ? (
                        <div className="inline-actions">
                            <button type="button" data-testid="approvals-approve"
                                    onClick={() => void send('APPROVED')} disabled={loading}>
                                Aprobar seleccionadas
                            </button>
                            <button type="button" className="danger" data-testid="approvals-reject"
                                    onClick={() => setRejecting(true)} disabled={loading}>
                                Rechazar seleccionadas
                            </button>
                        </div>
                    ) : (
                        <button type="button" data-testid="approvals-close"
                                onClick={() => void send('CLOSED')} disabled={loading}>
                            Cerrar seleccionadas
                        </button>
                    )}
                </div>

                <div className="table-shell">
                    <table>
                        <thead>
                        <tr>
                            <th/>
                            <th>Empleado</th>
                            <th>Proyecto</th>
                            <th>Fecha</th>
                            <th>Horas</th>
                            <th>Estado</th>
                            <th>Motivo</th>
                        </tr>
                        </thead>
                        <tbody>
                        {entries.length === 0 ? (
                            <tr>
                                <td colSpan={7} className="table-empty">
                                    No hay imputaciones en este estado para el periodo seleccionado.
                                </td>
                            </tr>
                        ) : (
                            entries.map((entry) => (
                                <tr key={entry.id} data-testid={`approval-row-${entry.id}`}>
                                    <td>
                                        <input
                                            type="checkbox"
                                            data-testid={`approval-entry-${entry.id}`}
                                            aria-label={`Seleccionar imputación del ${entry.entryDate}`}
                                            checked={selected.has(entry.id)}
                                            onChange={() => toggle(entry.id)}
                                        />
                                    </td>
                                    <td>{userById.get(entry.userId) ?? entry.userId}</td>
                                    <td>{projectById.get(entry.projectId) ?? entry.projectId}</td>
                                    <td>{entry.entryDate}</td>
                                    <td>{entry.hours}</td>
                                    <td><EntryStatusBadge status={entry.status}/></td>
                                    <td>{entry.rejectionReason ?? '—'}</td>
                                </tr>
                            ))
                        )}
                        </tbody>
                    </table>
                </div>
            </section>

            {rejecting ? (
                <ReasonDialog
                    title="Rechazar imputaciones"
                    description="Indica el motivo del rechazo. El empleado podrá corregirlas."
                    confirmLabel="Rechazar"
                    onCancel={() => setRejecting(false)}
                    onConfirm={(reason) => void send('REJECTED', reason)}
                />
            ) : null}
        </div>
    );
}
