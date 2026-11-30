/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

import {useMemo, useState} from 'react';
import {apiRequest} from '../api';
import type {ProjectDto, TimeEntryDto, TimeEntryStatus, UserDto} from '../types';
import {buildProjectLabels, buildUserLabels, errorMessage, TIME_ENTRY_STATUS_LABELS, userLabel,} from '../utils';
import {EntryEditorDialog} from './EntryEditorDialog';
import {EntryStatusBadge} from './EntryStatusBadge';

type Props = Readonly<{
    token: string;
    users: UserDto[];
    projects: ProjectDto[];
    fromDate: string;
    toDate: string;
    onError: (message: string) => void;
    onInfo: (message: string) => void;
}>;

const statusOptions: Array<{ value: '' | TimeEntryStatus; label: string }> = [
    {value: '', label: 'Todos los estados'},
    ...(Object.entries(TIME_ENTRY_STATUS_LABELS) as Array<[TimeEntryStatus, string]>).map(
        ([value, label]) => ({value, label}),
    ),
];

export function TeamPanel({token, users, projects, fromDate, toDate, onError, onInfo}: Props) {
    const [userId, setUserId] = useState('');
    const [projectId, setProjectId] = useState('');
    const [status, setStatus] = useState<'' | TimeEntryStatus>('');
    const [from, setFrom] = useState(fromDate);
    const [to, setTo] = useState(toDate);
    const [entries, setEntries] = useState<TimeEntryDto[]>([]);
    const [loading, setLoading] = useState(false);
    const [editingEntry, setEditingEntry] = useState<TimeEntryDto | null>(null);

    const userById = useMemo(() => buildUserLabels(users), [users]);
    const projectById = useMemo(() => buildProjectLabels(projects), [projects]);

    async function load() {
        setLoading(true);
        onError('');
        try {
            const params = new URLSearchParams({from, to});
            if (userId) params.set('userIds', userId);
            if (projectId) params.set('projectId', projectId);
            if (status) params.set('status', status);
            const data = await apiRequest<TimeEntryDto[]>(`/api/time-entries/team?${params.toString()}`, 'GET', token);
            setEntries(data);
        } catch (err) {
            onError(errorMessage(err, 'No se pudieron cargar las horas del equipo'));
        } finally {
            setLoading(false);
        }
    }

    return (
        <div className="dashboard-stack">
            <section className="panel">
                <div className="panel-head">
                    <div>
                        <span className="eyebrow">Supervisión</span>
                        <h2 className="panel-title">Horas del equipo</h2>
                        <p className="panel-description">
                            Consulta y ajusta las imputaciones de cualquier empleado en el rango activo.
                        </p>
                    </div>
                </div>

                <div className="filter-bar">
                    <label className="field compact-field">
                        <span>Empleado</span>
                        <select value={userId} onChange={(event) => setUserId(event.target.value)}>
                            <option value="">Todos</option>
                            {users.map((currentUser) => (
                                <option key={currentUser.id} value={currentUser.id}>
                                    {userLabel(currentUser)}
                                </option>
                            ))}
                        </select>
                    </label>

                    <label className="field compact-field">
                        <span>Proyecto</span>
                        <select value={projectId} onChange={(event) => setProjectId(event.target.value)}>
                            <option value="">Todos</option>
                            {projects.map((project) => (
                                <option key={project.id} value={project.id}>
                                    {project.name} ({project.code})
                                </option>
                            ))}
                        </select>
                    </label>

                    <label className="field compact-field">
                        <span>Estado</span>
                        <select value={status}
                                onChange={(event) => setStatus(event.target.value as '' | TimeEntryStatus)}>
                            {statusOptions.map((option) => (
                                <option key={option.value} value={option.value}>
                                    {option.label}
                                </option>
                            ))}
                        </select>
                    </label>

                    <label className="field compact-field">
                        <span>Desde</span>
                        <input type="date" value={from} onChange={(event) => setFrom(event.target.value)}/>
                    </label>

                    <label className="field compact-field">
                        <span>Hasta</span>
                        <input type="date" value={to} onChange={(event) => setTo(event.target.value)}/>
                    </label>

                    <button type="button" className="secondary" onClick={() => void load()} disabled={loading}>
                        {loading ? 'Cargando...' : 'Consultar'}
                    </button>
                </div>

                <div className="table-shell">
                    <table>
                        <thead>
                        <tr>
                            <th>Empleado</th>
                            <th>Proyecto</th>
                            <th>Fecha</th>
                            <th>Horas</th>
                            <th>Estado</th>
                            <th>Motivo</th>
                            <th>Acciones</th>
                        </tr>
                        </thead>
                        <tbody>
                        {entries.length === 0 ? (
                            <tr>
                                <td colSpan={7} className="table-empty">
                                    No hay imputaciones para los filtros seleccionados.
                                </td>
                            </tr>
                        ) : (
                            entries.map((entry) => (
                                <tr key={entry.id}>
                                    <td>{userById.get(entry.userId) ?? entry.userId}</td>
                                    <td>{projectById.get(entry.projectId) ?? entry.projectId}</td>
                                    <td>{entry.entryDate}</td>
                                    <td>{entry.hours}</td>
                                    <td><EntryStatusBadge status={entry.status}/></td>
                                    <td>{entry.rejectionReason ?? '—'}</td>
                                    <td>
                                        <button type="button" className="secondary"
                                                onClick={() => setEditingEntry(entry)}>
                                            Editar
                                        </button>
                                    </td>
                                </tr>
                            ))
                        )}
                        </tbody>
                    </table>
                </div>
            </section>

            {editingEntry ? (
                <EntryEditorDialog
                    key={editingEntry.id}
                    token={token}
                    entry={editingEntry}
                    projects={projects}
                    isAdmin
                    onClose={() => setEditingEntry(null)}
                    onSaved={(message) => {
                        onInfo(message);
                        void load();
                    }}
                    onError={onError}
                />
            ) : null}
        </div>
    );
}
