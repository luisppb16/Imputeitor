/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

import type {ReactNode} from 'react';
import {useCallback, useEffect, useMemo, useState} from 'react';
import './App.css';
import {apiDownload, apiRequest, apiUpload} from './api';
import {AccountActivationScreen} from './components/AccountActivationScreen';
import {ApprovalsPanel} from './components/ApprovalsPanel';
import {ChangePasswordDialog} from './components/ChangePasswordDialog';
import {EntryEditorDialog} from './components/EntryEditorDialog';
import {EntryStatusBadge} from './components/EntryStatusBadge';
import {PasswordRecoveryScreen} from './components/PasswordRecoveryScreen';
import {TeamPanel} from './components/TeamPanel';
import {buildProjectLabels, errorMessage} from './utils';
import type {
    AuditConfig,
    AuditEvent,
    BulkImportResult,
    EntryLine,
    HierarchyLinkDto,
    LoginResponse,
    PageResponse,
    ProjectDto,
    ReportFormat,
    ResendActivationRequest,
    SaveEntriesResponse,
    SystemRole,
    TimeEntryDto,
    UserDto,
    UserStatsDto,
    WeeklyTargetConfigDto,
} from './types';

type ExportSections = {
    imputaciones: boolean;
    usuarios: boolean;
    proyectos: boolean;
    auditoria: boolean;
};

type TabKey =
    | 'overview'
    | 'time'
    | 'team'
    | 'approvals'
    | 'users'
    | 'projects'
    | 'hierarchy'
    | 'audit'
    | 'settings'
    | 'reports';

type ThemeMode = 'light' | 'dark';

type AuthView =
    | 'login'
    | 'forgot'
    | 'activate'
    | 'reset'
    | 'activate-request'
    | 'activation-sent';

type EditableEntryLine = EntryLine & { id: string };

type NewUserForm = {
    employeeNumber: string;
    email: string;
    firstName: string;
    lastName: string;
    systemRole: SystemRole;
};

type NewProjectForm = {
    code: string;
    name: string;
    description: string;
    weeklyTargetHoursOverride: string;
};

type TabDefinition = {
    key: TabKey;
    label: string;
    description: string;
    icon: string;
    adminOnly?: boolean;
};

type SubmitLikeEvent = {
    preventDefault(): void;
};

type PanelProps = Readonly<{
    eyebrow?: string;
    title: string;
    description?: string;
    actions?: ReactNode;
    className?: string;
    children: ReactNode;
}>;

type StatCardProps = Readonly<{
    icon: string;
    value: number | string;
    label: string;
    hint?: string;
    onSelect: () => void;
    testId: string;
}>;

const emptyNewUser: NewUserForm = {
    employeeNumber: '',
    email: '',
    firstName: '',
    lastName: '',
    systemRole: 'USER',
};

const emptyNewProject: NewProjectForm = {
    code: '',
    name: '',
    description: '',
    weeklyTargetHoursOverride: '',
};

const localIsoDate = (date: Date) => {
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, '0');
    const day = String(date.getDate()).padStart(2, '0');
    return `${year}-${month}-${day}`;
};

const todayIso = () => localIsoDate(new Date());

const startOfWeekIso = () => {
    const date = new Date();
    const day = date.getDay();
    const diff = day === 0 ? -6 : 1 - day;
    date.setDate(date.getDate() + diff);
    return localIsoDate(date);
};

const endOfWeekIso = () => {
    const date = new Date(`${startOfWeekIso()}T00:00:00`);
    date.setDate(date.getDate() + 6);
    return localIsoDate(date);
};

const newLineId = () =>
    globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(16).slice(2)}`;

const emptyLine = (): EditableEntryLine => ({
    id: newLineId(),
    projectId: '',
    entryDate: todayIso(),
    endDate: '',
    hours: 8,
    notes: '',
});

const tabs: TabDefinition[] = [
    {
        key: 'overview',
        label: 'Resumen',
        description: 'Vista rápida del pulso operativo y tus accesos directos.',
        icon: '✦',
    },
    {
        key: 'time',
        label: 'Imputaciones',
        description: 'Registra horas con más claridad y revisa tu rango activo.',
        icon: '⏱',
    },
    {
        key: 'team',
        label: 'Equipo',
        description: 'Consulta y ajusta las horas imputadas por el equipo.',
        icon: '👥',
        adminOnly: true,
    },
    {
        key: 'approvals',
        label: 'Aprobaciones',
        description: 'Aprueba, rechaza o cierra las imputaciones del periodo.',
        icon: '✔',
        adminOnly: true,
    },
    {
        key: 'reports',
        label: 'Reportes',
        description: 'Exporta evidencias en Excel o PDF con el formato que necesites.',
        icon: '⬇',
        adminOnly: true,
    },
    {
        key: 'users',
        label: 'Usuarios',
        description: 'Alta, edición y mantenimiento del personal.',
        icon: '👥',
        adminOnly: true,
    },
    {
        key: 'projects',
        label: 'Proyectos',
        description: 'Gestiona catálogo, estado y metas por proyecto.',
        icon: '◫',
        adminOnly: true,
    },
    {
        key: 'hierarchy',
        label: 'Jerarquía',
        description: 'Define superiores y subordinados sin perder contexto.',
        icon: '🕸',
        adminOnly: true,
    },
    {
        key: 'audit',
        label: 'Auditoría',
        description: 'Traza actividad, eventos críticos y reglas de seguimiento.',
        icon: '🛡',
        adminOnly: true,
    },
    {
        key: 'settings',
        label: 'Configuración',
        description: 'Ajusta los límites globales de horas y validaciones.',
        icon: '⚙',
        adminOnly: true,
    },
];

const exportSectionMeta: Record<keyof ExportSections, { label: string; description: string; icon: string }> = {
    imputaciones: {
        label: 'Imputaciones',
        description: 'Horas registradas, notas y fechas del período.',
        icon: '⏳',
    },
    usuarios: {
        label: 'Usuarios',
        description: 'Información de empleados y estado dentro de la plataforma.',
        icon: '👤',
    },
    proyectos: {
        label: 'Proyectos',
        description: 'Catálogo de proyectos, códigos y activación.',
        icon: '📁',
    },
    auditoria: {
        label: 'Auditoría',
        description: 'Eventos de seguridad, cambios y trazabilidad administrativa.',
        icon: '🧾',
    },
};

const getSessionScopeDescription = (isAdmin: boolean) => {
    if (isAdmin) {
        return 'Acceso completo a operación, personas, aprobaciones y cumplimiento.';
    }

    return 'Espacio personal para imputar y consultar tus horas.';
};

const getRelationshipSummary = (hierarchyLinksCount: number) => ({
    value: hierarchyLinksCount,
    label: 'Relaciones jerárquicas',
    hint: 'Enlaces activos entre superiores y subordinados',
});

const getSupervisionSummary = (enabledAuditRules: number) => ({
    title: enabledAuditRules,
    description: `${enabledAuditRules} reglas de auditoría activas ahora mismo.`,
});

const getInitialTheme = (): ThemeMode => {
    if (globalThis.window === undefined) return 'dark';

    const savedTheme = globalThis.localStorage.getItem('imputeitor_theme');
    if (savedTheme === 'light' || savedTheme === 'dark') {
        return savedTheme;
    }

    return globalThis.window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
};

const formatDateTime = (value: string) => new Date(value).toLocaleString();

const buildFullName = (firstName?: string, lastName?: string, fallback = '') => {
    const fullName = [firstName?.trim(), lastName?.trim()].filter(Boolean).join(' ').trim();
    return fullName || fallback;
};

function Panel({eyebrow, title, description, actions, className, children}: PanelProps) {
    return (
        <section className={`panel ${className ?? ''}`.trim()}>
            <div className="panel-head">
                <div>
                    {eyebrow && <span className="eyebrow">{eyebrow}</span>}
                    <h2 className="panel-title">{title}</h2>
                    {description && <p className="panel-description">{description}</p>}
                </div>
                {actions ? <div className="panel-actions">{actions}</div> : null}
            </div>
            {children}
        </section>
    );
}

function StatCard({icon, value, label, hint, onSelect, testId}: StatCardProps) {
    return (
        <button
            type="button"
            className="stat-card stat-card-link"
            data-testid={testId}
            onClick={onSelect}
        >
            <span className="stat-icon">{icon}</span>
            <div className="stat-content">
                <strong>{value}</strong>
                <span>{label}</span>
                {hint ? <small>{hint}</small> : null}
            </div>
            <span className="stat-arrow" aria-hidden="true">→</span>
        </button>
    );
}

function App() {
    const [token, setToken] = useState('');
    const [user, setUser] = useState<UserDto | null>(null);
    const [activeTab, setActiveTab] = useState<TabKey>('overview');
    const [theme, setTheme] = useState<ThemeMode>(getInitialTheme);
    const [authView, setAuthView] = useState<AuthView>(() => {
        const view = new URLSearchParams(globalThis.location.search).get('view');
        if (
            view === 'activate' ||
            view === 'reset' ||
            view === 'forgot' ||
            view === 'activate-request'
        ) {
            return view;
        }
        return 'login';
    });
    const activationToken = new URLSearchParams(globalThis.location.search).get('token') ?? '';
    const [resendingActivation, setResendingActivation] = useState(false);
    const [changingPassword, setChangingPassword] = useState(false);
    const [editingMyEntry, setEditingMyEntry] = useState<TimeEntryDto | null>(null);

    const [employeeNumber, setEmployeeNumber] = useState('');
    const [password, setPassword] = useState('');

    const [allUsers, setAllUsers] = useState<UserDto[]>([]);
    const [users, setUsers] = useState<UserDto[]>([]);
    const [projects, setProjects] = useState<ProjectDto[]>([]);
    const [allProjects, setAllProjects] = useState<ProjectDto[]>([]);
    const [myEntries, setMyEntries] = useState<TimeEntryDto[]>([]);
    const [hierarchyLinks, setHierarchyLinks] = useState<HierarchyLinkDto[]>([]);
    const [auditConfigs, setAuditConfigs] = useState<AuditConfig[]>([]);
    const [auditEvents, setAuditEvents] = useState<AuditEvent[]>([]);
    const [weeklyConfig, setWeeklyConfig] = useState<WeeklyTargetConfigDto | null>(null);
    const [userStats, setUserStats] = useState<UserStatsDto>({
        activeNow: 0,
        totalRegistered: 0,
        windowMinutes: 5,
    });

    const [newUser, setNewUser] = useState<NewUserForm>(emptyNewUser);
    const [newProject, setNewProject] = useState<NewProjectForm>(emptyNewProject);
    const [selectedSuperiorId, setSelectedSuperiorId] = useState('');
    const [selectedSubordinateId, setSelectedSubordinateId] = useState('');

    const [lines, setLines] = useState<EditableEntryLine[]>([emptyLine()]);
    const [warnings, setWarnings] = useState<string[]>([]);

    const [fromDate, setFromDate] = useState(todayIso());
    const [toDate, setToDate] = useState(todayIso());
    const [auditFromDate, setAuditFromDate] = useState(todayIso());
    const [auditToDate, setAuditToDate] = useState(todayIso());
    const [sections, setSections] = useState<ExportSections>({
        imputaciones: true,
        usuarios: true,
        proyectos: true,
        auditoria: false,
    });
    const [reportFormat, setReportFormat] = useState<ReportFormat>('xlsx');

    const [error, setError] = useState('');
    const [info, setInfo] = useState('');
    const [loading, setLoading] = useState(false);

    const isAdmin = user?.systemRole === 'ADMIN';

    const clearSession = useCallback(() => {
        localStorage.removeItem('imputeitor_token');
        setToken('');
        setUser(null);
        setActiveTab('overview');
        setAuthView('login');
        setEmployeeNumber('');
        setPassword('');
        setLines([emptyLine()]);
        setWarnings([]);
        setMyEntries([]);
        setUsers([]);
        setAllUsers([]);
        setProjects([]);
        setAllProjects([]);
        setHierarchyLinks([]);
        setAuditConfigs([]);
        setAuditEvents([]);
        setWeeklyConfig(null);
        setUserStats({activeNow: 0, totalRegistered: 0, windowMinutes: 5});
        setChangingPassword(false);
        setEditingMyEntry(null);
        setResendingActivation(false);
        setError('');
        setInfo('');
    }, []);

    const doLogout = useCallback(() => {
        const currentToken = token;
        clearSession();
        if (currentToken) {
            void apiRequest<void>('/api/auth/logout', 'POST', currentToken).catch(() => undefined);
        }
    }, [clearSession, token]);

    function returnToLogin(message?: string) {
        globalThis.history.replaceState({}, '', globalThis.location.pathname);
        setAuthView('login');
        if (message) {
            setInfo(message);
        }
    }

    const loadAdminData = useCallback(async (currentToken: string) => {
        const [userPage, usersAllData, projectsAdmin, links, cfg, auditCfg] = await Promise.all([
            apiRequest<PageResponse<UserDto>>('/api/users?size=200&sort=employeeNumber,asc', 'GET', currentToken),
            apiRequest<UserDto[]>('/api/users/all', 'GET', currentToken),
            apiRequest<ProjectDto[]>('/api/projects/all', 'GET', currentToken),
            apiRequest<HierarchyLinkDto[]>('/api/hierarchy', 'GET', currentToken),
            apiRequest<WeeklyTargetConfigDto>('/api/projects/config', 'GET', currentToken),
            apiRequest<AuditConfig[]>('/api/audit/config', 'GET', currentToken),
        ]);

        setUsers(userPage.content);
        setAllUsers(usersAllData);
        setAllProjects(projectsAdmin);
        setProjects(projectsAdmin.filter((project) => project.active));
        setHierarchyLinks(links);
        setWeeklyConfig(cfg);
        setAuditConfigs(auditCfg);
    }, []);

    const loadInitialData = useCallback(async (currentToken: string) => {
        try {
            const isAdminUser = user?.systemRole === 'ADMIN';
            const [projectData, entriesData, statsData] = await Promise.all([
                isAdminUser
                    ? Promise.resolve<ProjectDto[]>([])
                    : apiRequest<ProjectDto[]>('/api/projects', 'GET', currentToken),
                apiRequest<TimeEntryDto[]>(
                    `/api/time-entries/my?from=${fromDate}&to=${toDate}`,
                    'GET',
                    currentToken,
                ),
                isAdminUser
                    ? apiRequest<UserStatsDto>('/api/users/stats?windowMinutes=5', 'GET', currentToken)
                    : Promise.resolve<UserStatsDto | null>(null),
            ]);

            if (!isAdminUser) {
                setProjects(projectData);
            }
            setMyEntries(entriesData);
            if (statsData) {
                setUserStats(statsData);
            }

            if (isAdminUser) {
                await loadAdminData(currentToken);
            }
        } catch (err) {
            setError(errorMessage(err, 'Error cargando datos iniciales'));
        }
    }, [fromDate, loadAdminData, toDate, user?.systemRole]);

    const hydrateSession = useCallback(async (currentToken: string) => {
        try {
            const me = await apiRequest<UserDto>('/api/auth/me', 'GET', currentToken);
            if (me.firstLogin) {
                clearSession();
                setInfo('Tu cuenta requiere activación. Inicia sesión para recibir el enlace.');
                return;
            }
            setUser(me);
        } catch {
            clearSession();
        }
    }, [clearSession]);

    useEffect(() => {
        if (
            authView === 'activate' ||
            authView === 'reset' ||
            authView === 'forgot' ||
            authView === 'activate-request'
        ) {
            localStorage.removeItem('imputeitor_token');
            return;
        }
        const savedToken = localStorage.getItem('imputeitor_token');
        if (!savedToken) return;
        setToken(savedToken);
        void hydrateSession(savedToken);
    }, [authView, hydrateSession]);

    useEffect(() => {
        const handleUnauthorized = (event: Event) => {
            const detail = (event as CustomEvent<string | undefined>).detail;
            clearSession();
            setError(detail ?? 'Sesión expirada. Por favor, inicia sesión de nuevo.');
        };

        window.addEventListener('unauthorized', handleUnauthorized);
        return () => window.removeEventListener('unauthorized', handleUnauthorized);
    }, [clearSession]);

    useEffect(() => {
        document.documentElement.dataset.theme = theme;
        localStorage.setItem('imputeitor_theme', theme);
    }, [theme]);

    useEffect(() => {
        if (!token) return;
        void loadInitialData(token);
    }, [token, loadInitialData]);

    async function handleLogin(e: SubmitLikeEvent) {
        e.preventDefault();
        setError('');
        setInfo('');
        setLoading(true);

        try {
            const login = await apiRequest<LoginResponse>('/api/auth/login', 'POST', undefined, {
                employeeNumber,
                password,
            });

            if (login.activationRequired || !login.token) {
                setPassword('');
                setAuthView('activation-sent');
                setInfo('Te hemos enviado un email para definir tu contraseña');
                return;
            }

            localStorage.setItem('imputeitor_token', login.token);
            setToken(login.token);
            setUser(login.user);
            setActiveTab('overview');
            setInfo('Sesión iniciada correctamente');
        } catch (err) {
            setError(errorMessage(err, 'No se pudo iniciar sesión'));
        } finally {
            setLoading(false);
        }
    }

    async function refreshMyEntries() {
        if (!token) return;
        try {
            const data = await apiRequest<TimeEntryDto[]>(
                `/api/time-entries/my?from=${fromDate}&to=${toDate}`,
                'GET',
                token,
            );
            setMyEntries(data);
        } catch (err) {
            setError(errorMessage(err, 'No se pudieron cargar las imputaciones'));
        }
    }

    async function refreshAuditEvents() {
        if (!token || !isAdmin) return;
        try {
            const fromIso = new Date(`${auditFromDate}T00:00:00`).toISOString();
            const toIso = new Date(`${auditToDate}T23:59:59`).toISOString();
            const page = await apiRequest<PageResponse<AuditEvent>>(
                `/api/audit/events?from=${encodeURIComponent(fromIso)}&to=${encodeURIComponent(toIso)}&size=50&sort=createdAt,desc`,
                'GET',
                token,
            );
            setAuditEvents(page.content);
        } catch (err) {
            setError(errorMessage(err, 'No se pudieron cargar los eventos'));
        }
    }

    async function submitEntries(e: SubmitLikeEvent) {
        e.preventDefault();
        if (!token) return;
        setError('');
        setInfo('');
        setWarnings([]);
        setLoading(true);

        try {
            const finalLines: Omit<EntryLine, 'endDate'>[] = [];
            for (const line of lines) {
                if (line.endDate && line.endDate >= line.entryDate) {
                    const startPos = new Date(line.entryDate);
                    const endPos = new Date(line.endDate);
                    const isSingleDay = startPos.getTime() === endPos.getTime();

                    for (let d = new Date(startPos); d <= endPos; d.setUTCDate(d.getUTCDate() + 1)) {
                        const dayOfWeek = d.getUTCDay();
                        if (!isSingleDay && (dayOfWeek === 0 || dayOfWeek === 6)) continue; // Skip fines de semana si es un rango de ms de 1 da

                        finalLines.push({
                            projectId: line.projectId,
                            entryDate: d.toISOString().slice(0, 10),
                            hours: Number(line.hours),
                            notes: line.notes,
                        });
                    }
                } else {
                    finalLines.push({
                        projectId: line.projectId,
                        entryDate: line.entryDate,
                        hours: Number(line.hours),
                        notes: line.notes,
                    });
                }
            }

            if (finalLines.length === 0) {
                setWarnings(['El rango seleccionado no incluye días laborables.']);
                return;
            }

            const payload = {
                entries: finalLines,
            };

            const result = await apiRequest<SaveEntriesResponse>('/api/time-entries', 'POST', token, payload);
            setWarnings([...new Set(result.warnings.map((warning) => warning.message))]);
            setLines([emptyLine()]);
            await refreshMyEntries();
            setInfo(`Se guardaron ${result.saved.length} imputaciones`);
        } catch (err) {
            setError(errorMessage(err, 'No se pudieron guardar las imputaciones'));
        } finally {
            setLoading(false);
        }
    }

    async function exportReport() {
        if (!token) return;

        setError('');
        setInfo('');

        try {
            const blob = await apiDownload(
                `/api/reports/export?from=${fromDate}&to=${toDate}&format=${reportFormat}`,
                token,
                sections,
            );
            const url = globalThis.URL.createObjectURL(blob);
            const anchor = document.createElement('a');
            anchor.href = url;
            anchor.download = `reporte_${fromDate}_${toDate}.${reportFormat}`;
            anchor.click();
            globalThis.URL.revokeObjectURL(url);
            setInfo('Reporte exportado correctamente');
        } catch (err) {
            setError(errorMessage(err, 'No se pudo exportar el reporte'));
        }
    }

    async function createUser(e: SubmitLikeEvent) {
        e.preventDefault();
        if (!token || !isAdmin) return;
        setError('');
        setInfo('');

        try {
            await apiRequest<UserDto>('/api/users', 'POST', token, newUser);
            setNewUser(emptyNewUser);
            await loadAdminData(token);
            setInfo('Usuario creado');
        } catch (err) {
            setError(errorMessage(err, 'No se pudo crear el usuario'));
        }
    }

    async function updateUser(currentUser: UserDto) {
        if (!token || !isAdmin) return;
        setError('');
        setInfo('');

        try {
            await apiRequest<UserDto>(`/api/users/${currentUser.id}`, 'PUT', token, {
                email: currentUser.email,
                firstName: currentUser.firstName,
                lastName: currentUser.lastName,
                systemRole: currentUser.systemRole,
                active: currentUser.active,
            });
            await loadAdminData(token);
            setInfo(`Usuario ${currentUser.employeeNumber} actualizado`);
        } catch (err) {
            setError(errorMessage(err, 'No se pudo actualizar el usuario'));
        }
    }

    async function resetUserPassword(userId: string) {
        if (!token || !isAdmin) return;
        setError('');
        setInfo('');

        try {
            await apiRequest<void>(`/api/users/${userId}/reset-password`, 'POST', token);
            setInfo('Contraseña del usuario reseteada');
        } catch (err) {
            setError(errorMessage(err, 'No se pudo resetear la contraseña'));
        }
    }

    async function createProject(e: SubmitLikeEvent) {
        e.preventDefault();
        if (!token || !isAdmin) return;
        setError('');
        setInfo('');

        try {
            await apiRequest<ProjectDto>('/api/projects', 'POST', token, {
                code: newProject.code,
                name: newProject.name,
                description: newProject.description,
                weeklyTargetHoursOverride: newProject.weeklyTargetHoursOverride
                    ? Number(newProject.weeklyTargetHoursOverride)
                    : null,
            });
            setNewProject(emptyNewProject);
            await loadAdminData(token);
            setInfo('Proyecto creado');
        } catch (err) {
            setError(errorMessage(err, 'No se pudo crear el proyecto'));
        }
    }

    async function updateProject(project: ProjectDto) {
        if (!token || !isAdmin) return;
        setError('');
        setInfo('');

        try {
            await apiRequest<ProjectDto>(`/api/projects/${project.id}`, 'PUT', token, {
                name: project.name,
                description: project.description,
                active: project.active,
                weeklyTargetHoursOverride:
                    project.weeklyTargetHoursOverride !== undefined && project.weeklyTargetHoursOverride !== null
                        ? Number(project.weeklyTargetHoursOverride)
                        : null,
            });
            await loadAdminData(token);
            setInfo(`Proyecto ${project.code} actualizado`);
        } catch (err) {
            setError(errorMessage(err, 'No se pudo actualizar el proyecto'));
        }
    }

    async function createHierarchyLink(e: SubmitLikeEvent) {
        e.preventDefault();
        if (!token || !isAdmin) return;
        setError('');
        setInfo('');

        try {
            await apiRequest<HierarchyLinkDto>('/api/hierarchy/links', 'POST', token, {
                superiorId: selectedSuperiorId,
                subordinateId: selectedSubordinateId,
            });
            setSelectedSuperiorId('');
            setSelectedSubordinateId('');
            await loadAdminData(token);
            setInfo('Relación de jerarquía creada');
        } catch (err) {
            setError(errorMessage(err, 'No se pudo crear el enlace de jerarquía'));
        }
    }

    async function deleteHierarchyLink(id: string) {
        if (!token || !isAdmin) return;
        setError('');
        setInfo('');

        try {
            await apiRequest<void>(`/api/hierarchy/links/${id}`, 'DELETE', token);
            await loadAdminData(token);
            setInfo('Relación eliminada');
        } catch (err) {
            setError(errorMessage(err, 'No se pudo eliminar la relación'));
        }
    }

    async function saveWeeklyConfig(e: SubmitLikeEvent) {
        e.preventDefault();
        if (!token || !isAdmin || !weeklyConfig) return;
        setError('');
        setInfo('');

        try {
            const updated = await apiRequest<WeeklyTargetConfigDto>('/api/projects/config', 'PUT', token, weeklyConfig);
            setWeeklyConfig(updated);
            setInfo('Configuración semanal actualizada');
        } catch (err) {
            setError(errorMessage(err, 'No se pudo actualizar la configuración'));
        }
    }

    async function saveAuditConfig() {
        if (!token || !isAdmin) return;
        setError('');
        setInfo('');

        const payload = Object.fromEntries(auditConfigs.map((cfg) => [cfg.eventType, cfg.enabled]));

        try {
            const updated = await apiRequest<AuditConfig[]>('/api/audit/config', 'PUT', token, payload);
            setAuditConfigs(updated);
            setInfo('Configuración de auditoría actualizada');
        } catch (err) {
            setError(errorMessage(err, 'No se pudo actualizar la auditoría'));
        }
    }

    async function importUsersCsv(file?: File) {
        if (!file || !token || !isAdmin) return;
        setError('');
        setInfo('');

        const formData = new FormData();
        formData.append('file', file);

        try {
            const result = await apiUpload<BulkImportResult>('/api/users/bulk-import', token, formData);
            await loadAdminData(token);
            const summary = `${result.created} creados, ${result.updated} actualizados, ${result.failed} fallidos`;
            if (result.failed > 0) {
                setError(`Importación de usuarios: ${summary}. ${result.errors.join(' ')}`);
            } else {
                setInfo(`Importación de usuarios: ${summary}`);
            }
        } catch (err) {
            setError(errorMessage(err, 'Error importando usuarios'));
        }
    }

    async function importProjectsCsv(file?: File) {
        if (!file || !token || !isAdmin) return;
        setError('');
        setInfo('');

        const formData = new FormData();
        formData.append('file', file);

        try {
            const imported = await apiUpload<number>('/api/projects/bulk-import', token, formData);
            await loadAdminData(token);
            setInfo(`Proyectos importados: ${imported}`);
        } catch (err) {
            setError(errorMessage(err, 'Error importando proyectos'));
        }
    }

    async function resendActivation() {
        setError('');
        setResendingActivation(true);
        const payload: ResendActivationRequest = {employeeNumber};
        try {
            await apiRequest<void>('/api/auth/activation/resend', 'POST', undefined, payload);
            setInfo('Si la cuenta requiere activación, se enviará un nuevo email');
        } catch (err) {
            setError(errorMessage(err, 'No se pudo reenviar la activación'));
        } finally {
            setResendingActivation(false);
        }
    }


    const visibleTabs = useMemo(
        () => tabs.filter((tab) => !tab.adminOnly || isAdmin),
        [isAdmin],
    );

    useEffect(() => {
        if (!visibleTabs.some((tab) => tab.key === activeTab) && visibleTabs.length > 0) {
            setActiveTab(visibleTabs[0].key);
        }
    }, [activeTab, visibleTabs]);

    const currentTab = visibleTabs.find((tab) => tab.key === activeTab) ?? visibleTabs[0];
    const totalTrackedHours = myEntries.reduce((sum, entry) => sum + entry.hours, 0);
    const activeProjectsCount = projects.filter((project) => project.active).length;
    const enabledAuditRules = auditConfigs.filter((config) => config.enabled).length;
    const selectedSectionsCount = Object.values(sections).filter(Boolean).length;
    const displayName = user
        ? buildFullName(user.firstName, user.lastName, user.fullName || user.employeeNumber)
        : 'Invitado';
    const firstName = user?.firstName?.trim() || displayName.split(' ')[0] || 'Equipo';
    const initials = displayName
        .split(' ')
        .filter(Boolean)
        .slice(0, 2)
        .map((part) => part[0]?.toUpperCase())
        .join('') || 'IM';
    const dateRangeLabel = `${fromDate} → ${toDate}`;
    const auditDateRangeLabel = `${auditFromDate} → ${auditToDate}`;
    const projectById = useMemo(() => buildProjectLabels(projects), [projects]);
    const sessionScopeDescription = getSessionScopeDescription(isAdmin);
    const relationshipSummary = getRelationshipSummary(hierarchyLinks.length);
    const supervisionSummary = getSupervisionSummary(enabledAuditRules);

    const toggleTheme = () => {
        setTheme((current) => (current === 'dark' ? 'light' : 'dark'));
    };

    const updateManagedUser = (id: string, changes: Partial<UserDto>) => {
        setUsers((prev) =>
            prev.map((item) => {
                if (item.id !== id) return item;
                const next = {...item, ...changes};
                return {
                    ...next,
                    fullName: buildFullName(next.firstName, next.lastName, next.fullName || item.fullName),
                };
            }),
        );
    };

    const updateManagedProject = (id: string, changes: Partial<ProjectDto>) => {
        setAllProjects((prev) => prev.map((item) => (item.id === id ? {...item, ...changes} : item)));
    };

    const updateManagedProjectHours = (id: string, rawValue: string) => {
        updateManagedProject(id, {
            weeklyTargetHoursOverride: rawValue ? Number(rawValue) : undefined,
        });
    };

    const updateAuditConfigEnabled = (id: string, enabled: boolean) => {
        setAuditConfigs((prev) => prev.map((item) => (item.id === id ? {...item, enabled} : item)));
    };

    const authScreen =
        authView === 'activate' ? (
            <AccountActivationScreen
                activationToken={activationToken}
                onCancel={() => returnToLogin()}
                onDone={(message) => returnToLogin(message)}
                onError={setError}
            />
        ) : authView === 'reset' ? (
            <PasswordRecoveryScreen
                mode="reset"
                resetToken={activationToken}
                onCancel={() => returnToLogin()}
                onDone={(message) => returnToLogin(message)}
                onError={setError}
            />
        ) : authView === 'forgot' ? (
            <PasswordRecoveryScreen
                mode="forgot"
                onCancel={() => returnToLogin()}
                onDone={(message) => returnToLogin(message)}
                onError={setError}
            />
        ) : authView === 'activate-request' ? (
            <PasswordRecoveryScreen
                mode="activate-request"
                onCancel={() => returnToLogin()}
                onDone={(message) => returnToLogin(message)}
                onError={setError}
            />
        ) : null;

    if (authScreen) {
        return (
            <main className="auth-shell">
                <div className="ambient ambient-a"/>
                <div className="ambient ambient-b"/>
                <section className="auth-single">
                    {authScreen}
                    {error ? (
                        <div className="toast error-tone" role="alert" data-testid="toast-error">
                            {error}
                        </div>
                    ) : null}
                    {info ? (
                        <div className="toast info-tone" role="status" data-testid="toast-info">
                            {info}
                        </div>
                    ) : null}
                </section>
            </main>
        );
    }

    if (!token || !user) {
        if (authView === 'activation-sent') {
            return (
                <main className="auth-shell">
                    <div className="ambient ambient-a"/>
                    <div className="ambient ambient-b"/>
                    <section className="auth-single">
                        <section className="panel auth-card">
                            <div className="auth-card-head">
                                <div>
                                    <span className="eyebrow">Activación</span>
                                    <h2 className="panel-title">Revisa tu correo</h2>
                                    <p className="panel-description">
                                        Hemos enviado un enlace de activación a la cuenta del empleado{' '}
                                        <strong>{employeeNumber}</strong>. Define tu contraseña para
                                        poder acceder.
                                    </p>
                                </div>
                            </div>

                            <div className="inline-actions">
                                <button
                                    type="button"
                                    onClick={() => void resendActivation()}
                                    disabled={resendingActivation}
                                >
                                    {resendingActivation ? 'Enviando...' : 'Reenviar email'}
                                </button>
                                <button type="button" className="ghost" onClick={() => setAuthView('login')}>
                                    Volver al acceso
                                </button>
                            </div>
                        </section>
                        {error ? <div className="toast error-tone">{error}</div> : null}
                        {info ? <div className="toast info-tone">{info}</div> : null}
                    </section>
                </main>
            );
        }

        return (
            <main className="auth-shell">
                <div className="ambient ambient-a"/>
                <div className="ambient ambient-b"/>
                <section className="auth-grid">
                    <div className="auth-copy">
                        <span className="eyebrow">Imputeitor · cockpit de operaciones</span>
                        <h1>Imputar horas ya no tiene por qué verse cutre.</h1>
                        <p>
                            Una entrada limpia, moderna y enfocada para que el equipo registre tiempos,
                            supervise actividad y saque reportes sin pelearse con la interfaz.
                        </p>

                        <div className="feature-list">
                            <article className="feature-card">
                                <strong>Modo oscuro real</strong>
                                <span>Superficies limpias, contraste cuidado y menos fatiga visual.</span>
                            </article>
                            <article className="feature-card">
                                <strong>Diseño orientado a operación</strong>
                                <span>Acciones rápidas, jerarquía clara y foco en lo importante.</span>
                            </article>
                            <article className="feature-card">
                                <strong>Reportes listos para salir</strong>
                                <span>Excel y PDF con un flujo mucho más agradable.</span>
                            </article>
                        </div>
                    </div>

                    <section className="panel auth-card">
                        <div className="auth-card-head">
                            <div>
                                <span className="eyebrow">Acceso</span>
                                <h2 className="panel-title">Bienvenido de vuelta</h2>
                                <p className="panel-description">Entra con tu número de empleado para abrir tu
                                    workspace.</p>
                            </div>

                            <button
                                type="button"
                                className="secondary"
                                onClick={toggleTheme}
                            >
                                {theme === 'dark' ? '☀ Claro' : '🌙 Oscuro'}
                            </button>
                        </div>

                        <form onSubmit={handleLogin} className="form-grid">
                            <label className="field">
                                <span>Número de empleado</span>
                                <input
                                    data-testid="login-employee-number"
                                    value={employeeNumber}
                                    onChange={(e) => setEmployeeNumber(e.target.value)}
                                    placeholder="Ej: 000123"
                                    pattern="[0-9]{6}"
                                    maxLength={6}
                                    required
                                />
                            </label>

                            <label className="field">
                                <span>Contraseña</span>
                                <input
                                    data-testid="login-password"
                                    type="password"
                                    value={password}
                                    onChange={(e) => setPassword(e.target.value)}
                                    placeholder="Tu contraseña"
                                    required
                                />
                            </label>

                            <button type="submit" data-testid="login-submit" disabled={loading}>
                                {loading ? 'Entrando...' : 'Entrar al workspace'}
                            </button>
                            <button
                                type="button"
                                className="ghost"
                                data-testid="login-forgot-password"
                                onClick={() => {
                                    setError('');
                                    setAuthView('forgot');
                                }}
                            >
                                ¿Olvidaste tu contraseña?
                            </button>
                            <button
                                type="button"
                                className="ghost"
                                data-testid="login-activate-request"
                                onClick={() => {
                                    setError('');
                                    setAuthView('activate-request');
                                }}
                            >
                                Primer acceso / Activar cuenta
                            </button>
                        </form>

                        {error ? (
                            <div
                                className="inline-message error-tone"
                                role="alert"
                                data-testid="login-error"
                            >
                                {error}
                            </div>
                        ) : null}
                        {info ? (
                            <div
                                className="inline-message info-tone"
                                role="status"
                                data-testid="login-info"
                            >
                                {info}
                            </div>
                        ) : null}
                    </section>
                </section>
            </main>
        );
    }

    return (
        <main className="app-shell">
            <div className="ambient ambient-a"/>
            <div className="ambient ambient-b"/>

            <header className="panel hero-shell">
                <div className="hero-copy">
                    <span className="eyebrow">Workspace de imputación</span>
                    <h1>Programa de imputación, ahora con una pinta bastante más seria.</h1>
                    <p>
                        Controla tiempos, personas, proyectos, jerarquía y exportaciones desde una interfaz
                        minimalista, moderna y con foco en productividad.
                    </p>

                    <div className="chip-row">
                        {isAdmin ? (
                            <>
                                <span className="chip">
                                    <strong>{userStats.activeNow}</strong> activos ahora
                                </span>
                                <span className="chip">
                                    <strong>{userStats.totalRegistered}</strong> registrados
                                </span>
                            </>
                        ) : null}
                        <span className="chip">
                            <strong>{theme === 'dark' ? 'Dark' : 'Light'}</strong> mode
                        </span>
                    </div>
                </div>

                <div className="hero-side">
                    <div className="profile-badge">
                        <div className="avatar-badge">{initials}</div>
                        <div>
                            <strong>{displayName}</strong>
                            <span>
                {user.employeeNumber} · {user.systemRole}
              </span>
                        </div>
                    </div>

                    <div className="hero-buttons">
                        <button
                            type="button"
                            className="secondary"
                            onClick={toggleTheme}
                        >
                            {theme === 'dark' ? '☀ Cambiar a claro' : '🌙 Cambiar a oscuro'}
                        </button>
                        <button
                            type="button"
                            className="secondary"
                            data-testid="change-password"
                            onClick={() => setChangingPassword(true)}
                        >
                            Cambiar contraseña
                        </button>
                        <button
                            type="button"
                            className="ghost"
                            data-testid="logout"
                            onClick={doLogout}
                        >
                            Cerrar sesión
                        </button>
                    </div>
                </div>
            </header>

            <section className="workspace-layout">
                <aside className="panel nav-panel">
                    <div className="nav-brand">
                        <div className="brand-mark">I</div>
                        <div>
                            <strong>Imputeitor</strong>
                            <span className="tiny-label">Minimal ops cockpit</span>
                        </div>
                    </div>

                    <div className="nav-profile">
                        <span className="tiny-label">Sesión actual</span>
                        <strong>{displayName}</strong>
                        <p>{sessionScopeDescription}</p>
                    </div>

                    <nav className="nav-list">
                        {visibleTabs.map((tab) => (
                            <button
                                key={tab.key}
                                type="button"
                                data-testid={`nav-${tab.key}`}
                                className={`nav-item ${activeTab === tab.key ? 'active' : ''}`}
                                onClick={() => setActiveTab(tab.key)}
                            >
                                <span className="nav-icon">{tab.icon}</span>
                                <span className="nav-copy">
                  <strong>{tab.label}</strong>
                  <small>{tab.description}</small>
                </span>
                            </button>
                        ))}
                    </nav>

                    {isAdmin ? (
                        <div className="nav-footer">
                            <span className="tiny-label">Pulso de la plataforma</span>
                            <strong>{userStats.activeNow} usuarios activos</strong>
                            <p>
                                Ventana de {userStats.windowMinutes} minutos · {userStats.totalRegistered} usuarios
                                registrados.
                            </p>
                        </div>
                    ) : null}
                </aside>

                <div className="workspace-main">
                    <section className="panel page-banner">
                        <div>
              <span className="eyebrow">
                {currentTab?.icon} {currentTab?.label}
              </span>
                            <h2 className="panel-title">{currentTab?.label}</h2>
                            <p className="panel-description">{currentTab?.description}</p>
                        </div>

                        <div className="metric-strip">
                            <div className="metric-pill">
                                <span>Rango activo</span>
                                <strong>{dateRangeLabel}</strong>
                            </div>
                            {isAdmin ? (
                                <div className="metric-pill">
                                    <span>Usuarios activos</span>
                                    <strong>{userStats.activeNow}</strong>
                                </div>
                            ) : null}
                            {isAdmin ? (
                                <div className="metric-pill">
                                    <span>Secciones reporte</span>
                                    <strong>{selectedSectionsCount}</strong>
                                </div>
                            ) : null}
                        </div>
                    </section>

                    {activeTab === 'overview' && (
                        <div className="dashboard-stack">
                            <Panel
                                eyebrow="Resumen ejecutivo"
                                title={`Hola, ${firstName}`}
                                description="Todo lo importante del periodo actual, sin ruido innecesario."
                                actions={
                                    <div className="inline-actions">
                                        <button type="button" className="secondary"
                                                onClick={() => setActiveTab('time')}>
                                            Imputar horas
                                        </button>
                                        {isAdmin ? (
                                            <button type="button" className="ghost"
                                                    onClick={() => setActiveTab('reports')}>
                                                Exportar reporte
                                            </button>
                                        ) : null}
                                    </div>
                                }
                            >
                                <div className="stats-grid">
                                    {isAdmin ? (
                                        <StatCard
                                            icon="📁"
                                            value={activeProjectsCount}
                                            label="Proyectos activos"
                                            hint="Disponibles para imputar en este momento"
                                            onSelect={() => setActiveTab('projects')}
                                            testId="stat-projects"
                                        />
                                    ) : null}
                                    <StatCard
                                        icon="🧾"
                                        value={myEntries.length}
                                        label="Imputaciones en rango"
                                        hint={dateRangeLabel}
                                        onSelect={() => setActiveTab('time')}
                                        testId="stat-entries"
                                    />
                                    <StatCard
                                        icon="⏳"
                                        value={`${totalTrackedHours.toFixed(1)} h`}
                                        label="Horas registradas"
                                        hint="Suma total del periodo seleccionado"
                                        onSelect={() => setActiveTab('time')}
                                        testId="stat-hours"
                                    />
                                    {isAdmin ? (
                                        <>
                                            <StatCard
                                                icon="🟢"
                                                value={userStats.activeNow}
                                                label="Usuarios activos"
                                                hint={`Actividad detectada en ${userStats.windowMinutes} min`}
                                                onSelect={() => setActiveTab('users')}
                                                testId="stat-users-active"
                                            />
                                            <StatCard
                                                icon="👤"
                                                value={userStats.totalRegistered}
                                                label="Usuarios registrados"
                                                hint="Base total de la plataforma"
                                                onSelect={() => setActiveTab('users')}
                                                testId="stat-users-total"
                                            />
                                            <StatCard
                                                icon="🧩"
                                                value={relationshipSummary.value}
                                                label={relationshipSummary.label}
                                                hint={relationshipSummary.hint}
                                                onSelect={() => setActiveTab('hierarchy')}
                                                testId="stat-hierarchy"
                                            />
                                        </>
                                    ) : null}
                                </div>
                            </Panel>

                            <div className="spotlight-grid">
                                <Panel
                                    eyebrow="Pulso"
                                    title="Estado operativo"
                                    description="Indicadores rápidos para saber cómo está respirando la plataforma."
                                >
                                    <div className="insight-list">
                                        {isAdmin ? (
                                            <button
                                                type="button"
                                                className="insight-card insight-card-link"
                                                data-testid="insight-activity"
                                                onClick={() => setActiveTab('users')}
                                            >
                                                <span className="tiny-label">Actividad actual</span>
                                                <strong>{userStats.activeNow} personas activas</strong>
                                                <p>
                                                    Se consideran activas si han tenido presencia en los
                                                    últimos {userStats.windowMinutes}{' '}
                                                    minutos.
                                                </p>
                                            </button>
                                        ) : null}
                                        <button
                                            type="button"
                                            className="insight-card insight-card-link"
                                            data-testid="insight-range"
                                            onClick={() => setActiveTab('time')}
                                        >
                                            <span className="tiny-label">Tu rango</span>
                                            <strong>{myEntries.length} registros visibles</strong>
                                            <p>Filtro de fechas actual: {dateRangeLabel}.</p>
                                        </button>
                                        {isAdmin ? (
                                            <button
                                                type="button"
                                                className="insight-card insight-card-link"
                                                data-testid="insight-supervision"
                                                onClick={() => setActiveTab('audit')}
                                            >
                                                <span className="tiny-label">Supervisión</span>
                                                <strong>{supervisionSummary.title}</strong>
                                                <p>{supervisionSummary.description}</p>
                                            </button>
                                        ) : null}
                                    </div>
                                </Panel>

                                <Panel
                                    eyebrow="Acciones rápidas"
                                    title="Qué quieres hacer ahora"
                                    description="Atajos limpios para los flujos más repetidos del día a día."
                                >
                                    <div className="quick-actions-grid">
                                        <button type="button" className="quick-action"
                                                onClick={() => setActiveTab('time')}>
                                            <span>⏱</span>
                                            <div>
                                                <strong>Registrar horas</strong>
                                                <small>Abre el editor de líneas e imputa sin salirte del ritmo.</small>
                                            </div>
                                        </button>
                                        {isAdmin ? (
                                            <button type="button" className="quick-action"
                                                    onClick={() => setActiveTab('reports')}>
                                                <span>⬇</span>
                                                <div>
                                                    <strong>Descargar reporte</strong>
                                                    <small>Prepara exportaciones en Excel o PDF.</small>
                                                </div>
                                            </button>
                                        ) : null}
                                        {isAdmin ? (
                                            <button type="button" className="quick-action"
                                                    onClick={() => setActiveTab('users')}>
                                                <span>👥</span>
                                                <div>
                                                    <strong>Gestionar usuarios</strong>
                                                    <small>Actualiza roles, estado y reseteos de acceso.</small>
                                                </div>
                                            </button>
                                        ) : null}
                                        {isAdmin ? (
                                            <button type="button" className="quick-action"
                                                    onClick={() => setActiveTab('projects')}>
                                                <span>📁</span>
                                                <div>
                                                    <strong>Revisar proyectos</strong>
                                                    <small>Activa, ajusta y ordena el catálogo de trabajo.</small>
                                                </div>
                                            </button>
                                        ) : null}
                                    </div>
                                </Panel>
                            </div>
                        </div>
                    )}

                    {activeTab === 'time' && (
                        <div className="dashboard-stack">
                            <Panel
                                eyebrow="Editor de imputación"
                                title="Nueva imputación"
                                description="Registra varias líneas en un solo gesto y mantén el contexto siempre visible."
                            >
                                <form onSubmit={submitEntries} className="form-grid">
                                    <div className="line-editor">
                                        {lines.map((line, index) => (
                                            <article key={line.id} className="line-card"
                                                     data-testid={`entry-line-${index}`}>
                                                <label className="field compact-field">
                                                    <span>Proyecto</span>
                                                    <select
                                                        data-testid={`entry-project-${index}`}
                                                        value={line.projectId}
                                                        onChange={(e) =>
                                                            setLines((prev) =>
                                                                prev.map((item, currentIndex) =>
                                                                    currentIndex === index
                                                                        ? {...item, projectId: e.target.value}
                                                                        : item,
                                                                ),
                                                            )
                                                        }
                                                        required
                                                    >
                                                        <option value="">Selecciona proyecto</option>
                                                        {projects.map((project) => (
                                                            <option key={project.id} value={project.id}>
                                                                {project.name} ({project.code})
                                                            </option>
                                                        ))}
                                                    </select>
                                                </label>

                                                <label className="field compact-field">
                                                    <span>Fecha Desde</span>
                                                    <input
                                                        data-testid={`entry-date-${index}`}
                                                        type="date"
                                                        value={line.entryDate}
                                                        onChange={(e) =>
                                                            setLines((prev) =>
                                                                prev.map((item, currentIndex) =>
                                                                    currentIndex === index
                                                                        ? {...item, entryDate: e.target.value}
                                                                        : item,
                                                                ),
                                                            )
                                                        }
                                                        required
                                                    />
                                                </label>

                                                <label className="field compact-field">
                                                    <span>Fecha Hasta</span>
                                                    <input
                                                        data-testid={`entry-end-date-${index}`}
                                                        type="date"
                                                        value={line.endDate ?? ''}
                                                        min={line.entryDate}
                                                        onChange={(e) =>
                                                            setLines((prev) =>
                                                                prev.map((item, currentIndex) =>
                                                                    currentIndex === index
                                                                        ? {...item, endDate: e.target.value}
                                                                        : item,
                                                                ),
                                                            )
                                                        }
                                                    />
                                                </label>

                                                <label className="field compact-field">
                                                    <span>Horas</span>
                                                    <input
                                                        data-testid={`entry-hours-${index}`}
                                                        type="number"
                                                        min="0"
                                                        max="24"
                                                        step="0.5"
                                                        value={line.hours}
                                                        onChange={(e) =>
                                                            setLines((prev) =>
                                                                prev.map((item, currentIndex) =>
                                                                    currentIndex === index
                                                                        ? {...item, hours: Number(e.target.value)}
                                                                        : item,
                                                                ),
                                                            )
                                                        }
                                                        required
                                                    />
                                                </label>

                                                <label className="field compact-field">
                                                    <span>Notas</span>
                                                    <input
                                                        data-testid={`entry-notes-${index}`}
                                                        placeholder="Añade contexto si hace falta"
                                                        value={line.notes ?? ''}
                                                        onChange={(e) =>
                                                            setLines((prev) =>
                                                                prev.map((item, currentIndex) =>
                                                                    currentIndex === index
                                                                        ? {...item, notes: e.target.value}
                                                                        : item,
                                                                ),
                                                            )
                                                        }
                                                    />
                                                </label>

                                                <button
                                                    type="button"
                                                    className="ghost icon-button"
                                                    data-testid={`entry-remove-${index}`}
                                                    onClick={() =>
                                                        setLines((prev) =>
                                                            prev.filter((_, currentIndex) => currentIndex !== index),
                                                        )
                                                    }
                                                    disabled={lines.length === 1}
                                                >
                                                    Eliminar
                                                </button>
                                            </article>
                                        ))}
                                    </div>

                                    <div className="inline-actions">
                                        <button type="button" className="secondary"
                                                data-testid="entry-add-line"
                                                onClick={() => setLines((prev) => [...prev, emptyLine()])}>
                                            + Añadir fila
                                        </button>
                                        <button type="submit" data-testid="entry-save" disabled={loading}>
                                            {loading ? 'Guardando...' : 'Guardar imputaciones'}
                                        </button>
                                    </div>
                                </form>
                            </Panel>

                            <Panel
                                eyebrow="Historial"
                                title="Mis imputaciones"
                                description="Revisa el rango activo y actualiza la tabla cuando quieras."
                                actions={
                                    <div className="filter-bar">
                                        <label className="field compact-field">
                                            <span>Desde</span>
                                            <input type="date" value={fromDate}
                                                   onChange={(e) => setFromDate(e.target.value)}/>
                                        </label>
                                        <label className="field compact-field">
                                            <span>Hasta</span>
                                            <input type="date" value={toDate}
                                                   onChange={(e) => setToDate(e.target.value)}/>
                                        </label>
                                        <button type="button" className="secondary"
                                                data-testid="my-entries-refresh"
                                                onClick={() => void refreshMyEntries()}>
                                            Actualizar
                                        </button>
                                    </div>
                                }
                            >
                                <div className="table-shell">
                                    <table>
                                        <thead>
                                        <tr>
                                            <th>Fecha</th>
                                            <th>Proyecto</th>
                                            <th>Horas</th>
                                            <th>Estado</th>
                                            <th>Motivo</th>
                                            <th>Notas</th>
                                            <th>Acciones</th>
                                        </tr>
                                        </thead>
                                        <tbody>
                                        {myEntries.length === 0 ? (
                                            <tr>
                                                <td colSpan={7} className="table-empty">
                                                    No hay imputaciones para el rango seleccionado.
                                                </td>
                                            </tr>
                                        ) : (
                                            myEntries.map((entry) => (
                                                <tr key={entry.id} data-testid={`my-entry-row-${entry.id}`}>
                                                    <td>{entry.entryDate}</td>
                                                    <td>{projectById.get(entry.projectId) ?? entry.projectId}</td>
                                                    <td>{entry.hours}</td>
                                                    <td><EntryStatusBadge status={entry.status}/></td>
                                                    <td>{entry.rejectionReason ?? '—'}</td>
                                                    <td>{entry.notes?.trim() ? entry.notes : '—'}</td>
                                                    <td>
                                                        {isAdmin || entry.status === 'PENDING' || entry.status === 'REJECTED' ? (
                                                            <button type="button" className="secondary"
                                                                    data-testid={`my-entry-edit-${entry.id}`}
                                                                    onClick={() => setEditingMyEntry(entry)}>
                                                                Editar
                                                            </button>
                                                        ) : (
                                                            <span className="tiny-label">Solo administración</span>
                                                        )}
                                                    </td>
                                                </tr>
                                            ))
                                        )}
                                        </tbody>
                                    </table>
                                </div>
                            </Panel>

                            {editingMyEntry ? (
                                <EntryEditorDialog
                                    key={editingMyEntry.id}
                                    token={token}
                                    entry={editingMyEntry}
                                    projects={isAdmin ? allProjects : projects}
                                    isAdmin={isAdmin}
                                    onClose={() => setEditingMyEntry(null)}
                                    onSaved={(message) => {
                                        setInfo(message);
                                        void refreshMyEntries();
                                    }}
                                    onError={setError}
                                />
                            ) : null}
                        </div>
                    )}

                    {activeTab === 'team' && isAdmin && (
                        <TeamPanel
                            token={token}
                            users={allUsers}
                            projects={allProjects}
                            fromDate={startOfWeekIso()}
                            toDate={endOfWeekIso()}
                            onError={setError}
                            onInfo={setInfo}
                        />
                    )}

                    {activeTab === 'approvals' && isAdmin && (
                        <ApprovalsPanel
                            token={token}
                            users={allUsers}
                            projects={allProjects}
                            fromDate={startOfWeekIso()}
                            toDate={endOfWeekIso()}
                            onError={setError}
                            onInfo={setInfo}
                        />
                    )}

                    {activeTab === 'users' && isAdmin && (
                        <div className="dashboard-stack">
                            <Panel
                                eyebrow="Alta de personal"
                                title="Crear usuario"
                                description="Un formulario más claro para dar de alta empleados sin perder tiempo."
                            >
                                <form className="form-grid grid-5" onSubmit={createUser}>
                                    <label className="field">
                                        <span>Número empleado</span>
                                        <input
                                            value={newUser.employeeNumber}
                                            onChange={(e) => setNewUser((prev) => ({
                                                ...prev,
                                                employeeNumber: e.target.value
                                            }))}
                                            placeholder="Ej: 000127"
                                            required
                                        />
                                    </label>
                                    <label className="field">
                                        <span>Email</span>
                                        <input
                                            type="email"
                                            value={newUser.email}
                                            onChange={(e) => setNewUser((prev) => ({...prev, email: e.target.value}))}
                                            placeholder="nombre@empresa.com"
                                            required
                                        />
                                    </label>
                                    <label className="field">
                                        <span>Nombre</span>
                                        <input
                                            value={newUser.firstName}
                                            onChange={(e) => setNewUser((prev) => ({
                                                ...prev,
                                                firstName: e.target.value
                                            }))}
                                            placeholder="Nombre"
                                        />
                                    </label>
                                    <label className="field">
                                        <span>Apellido</span>
                                        <input
                                            value={newUser.lastName}
                                            onChange={(e) => setNewUser((prev) => ({
                                                ...prev,
                                                lastName: e.target.value
                                            }))}
                                            placeholder="Apellido"
                                        />
                                    </label>
                                    <label className="field">
                                        <span>Rol</span>
                                        <select
                                            value={newUser.systemRole}
                                            onChange={(e) =>
                                                setNewUser((prev) => ({
                                                    ...prev,
                                                    systemRole: e.target.value as SystemRole
                                                }))
                                            }
                                        >
                                            <option value="USER">USER</option>
                                            <option value="ADMIN">ADMIN</option>
                                        </select>
                                    </label>

                                    <button type="submit">Crear usuario</button>
                                </form>
                            </Panel>

                            <Panel
                                eyebrow="Base de usuarios"
                                title="Gestión de usuarios"
                                description="Edición inline, cambios rápidos y reseteo de acceso desde una sola vista."
                            >
                                <div className="stats-inline">
                  <span className="mini-stat">
                    <strong>{users.length}</strong>
                    <small>Total listados</small>
                  </span>
                                    <span className="mini-stat">
                    <strong>{users.filter((currentUser) => currentUser.active).length}</strong>
                    <small>Activos</small>
                  </span>
                                    <span className="mini-stat">
                    <strong>{users.filter((currentUser) => currentUser.systemRole === 'ADMIN').length}</strong>
                    <small>Admins</small>
                  </span>
                                </div>

                                <div className="table-shell">
                                    <table>
                                        <thead>
                                        <tr>
                                            <th>Empleado</th>
                                            <th>Email</th>
                                            <th>Nombre</th>
                                            <th>Apellido</th>
                                            <th>Rol</th>
                                            <th>Estado</th>
                                            <th>Acciones</th>
                                        </tr>
                                        </thead>
                                        <tbody>
                                        {users.length === 0 ? (
                                            <tr>
                                                <td colSpan={7} className="table-empty">
                                                    No hay usuarios cargados todavía.
                                                </td>
                                            </tr>
                                        ) : (
                                            users.map((currentUser) => (
                                                <tr key={currentUser.id}>
                                                    <td>
                                                        <div className="entity-id">
                                                            <strong>{currentUser.employeeNumber}</strong>
                                                            <small>{currentUser.fullName}</small>
                                                        </div>
                                                    </td>
                                                    <td>
                                                        <input
                                                            value={currentUser.email}
                                                            onChange={(e) => updateManagedUser(currentUser.id, {email: e.target.value})}
                                                        />
                                                    </td>
                                                    <td>
                                                        <input
                                                            value={currentUser.firstName ?? ''}
                                                            onChange={(e) => updateManagedUser(currentUser.id, {firstName: e.target.value})}
                                                        />
                                                    </td>
                                                    <td>
                                                        <input
                                                            value={currentUser.lastName ?? ''}
                                                            onChange={(e) => updateManagedUser(currentUser.id, {lastName: e.target.value})}
                                                        />
                                                    </td>
                                                    <td>
                                                        <select
                                                            value={currentUser.systemRole}
                                                            onChange={(e) =>
                                                                updateManagedUser(currentUser.id, {
                                                                    systemRole: e.target.value as SystemRole,
                                                                })
                                                            }
                                                        >
                                                            <option value="USER">USER</option>
                                                            <option value="ADMIN">ADMIN</option>
                                                        </select>
                                                    </td>
                                                    <td>
                                                        <label className="toggle-inline">
                                                            <input
                                                                type="checkbox"
                                                                checked={currentUser.active}
                                                                onChange={(e) => updateManagedUser(currentUser.id, {active: e.target.checked})}
                                                            />
                                                            <span
                                                                className={`status-pill ${currentUser.active ? 'is-success' : 'is-muted'}`}>
                                  {currentUser.active ? 'Activo' : 'Inactivo'}
                                </span>
                                                        </label>
                                                    </td>
                                                    <td>
                                                        <div className="cell-actions">
                                                            <button type="button" className="secondary"
                                                                    onClick={() => void updateUser(currentUser)}>
                                                                Guardar
                                                            </button>
                                                            <button type="button" className="ghost"
                                                                    onClick={() => void resetUserPassword(currentUser.id)}>
                                                                Reset pass
                                                            </button>
                                                        </div>
                                                    </td>
                                                </tr>
                                            ))
                                        )}
                                        </tbody>
                                    </table>
                                </div>
                            </Panel>
                        </div>
                    )}

                    {activeTab === 'projects' && isAdmin && (
                        <div className="dashboard-stack">
                            <Panel
                                eyebrow="Catálogo"
                                title="Crear proyecto"
                                description="Define nuevos proyectos con una presentación más clara y ordenada."
                            >
                                <form className="form-grid grid-4" onSubmit={createProject}>
                                    <label className="field">
                                        <span>Código</span>
                                        <input
                                            value={newProject.code}
                                            onChange={(e) => setNewProject((prev) => ({...prev, code: e.target.value}))}
                                            placeholder="PRJ-001"
                                            required
                                        />
                                    </label>
                                    <label className="field">
                                        <span>Nombre</span>
                                        <input
                                            value={newProject.name}
                                            onChange={(e) => setNewProject((prev) => ({...prev, name: e.target.value}))}
                                            placeholder="Proyecto Alfa"
                                            required
                                        />
                                    </label>
                                    <label className="field">
                                        <span>Descripción</span>
                                        <input
                                            value={newProject.description}
                                            onChange={(e) => setNewProject((prev) => ({
                                                ...prev,
                                                description: e.target.value
                                            }))}
                                            placeholder="Descripción breve"
                                        />
                                    </label>
                                    <label className="field">
                                        <span>Horas objetivo</span>
                                        <input
                                            type="number"
                                            step="0.5"
                                            value={newProject.weeklyTargetHoursOverride}
                                            onChange={(e) =>
                                                setNewProject((prev) => ({
                                                    ...prev,
                                                    weeklyTargetHoursOverride: e.target.value
                                                }))
                                            }
                                            placeholder="Opcional"
                                        />
                                    </label>

                                    <button type="submit">Crear proyecto</button>
                                </form>
                            </Panel>

                            <Panel
                                eyebrow="Catálogo vivo"
                                title="Gestión de proyectos"
                                description="Ajusta nombre, descripción, objetivo y estado con una tabla mucho más digerible."
                            >
                                <div className="table-shell">
                                    <table>
                                        <thead>
                                        <tr>
                                            <th>Código</th>
                                            <th>Nombre</th>
                                            <th>Descripción</th>
                                            <th>Objetivo semanal</th>
                                            <th>Activo</th>
                                            <th>Acciones</th>
                                        </tr>
                                        </thead>
                                        <tbody>
                                        {allProjects.length === 0 ? (
                                            <tr>
                                                <td colSpan={6} className="table-empty">
                                                    No hay proyectos cargados todavía.
                                                </td>
                                            </tr>
                                        ) : (
                                            allProjects.map((project) => (
                                                <tr key={project.id}>
                                                    <td>
                                                        <div className="entity-id">
                                                            <strong>{project.code}</strong>
                                                            <small>{project.active ? 'Disponible' : 'Pausado'}</small>
                                                        </div>
                                                    </td>
                                                    <td>
                                                        <input
                                                            value={project.name}
                                                            onChange={(e) => updateManagedProject(project.id, {name: e.target.value})}
                                                        />
                                                    </td>
                                                    <td>
                                                        <input
                                                            value={project.description ?? ''}
                                                            onChange={(e) => updateManagedProject(project.id, {description: e.target.value})}
                                                        />
                                                    </td>
                                                    <td>
                                                        <input
                                                            type="number"
                                                            step="0.5"
                                                            value={project.weeklyTargetHoursOverride ?? ''}
                                                            onChange={(e) => updateManagedProjectHours(project.id, e.target.value)}
                                                        />
                                                    </td>
                                                    <td>
                                                        <label className="toggle-inline">
                                                            <input
                                                                type="checkbox"
                                                                checked={project.active}
                                                                onChange={(e) => updateManagedProject(project.id, {active: e.target.checked})}
                                                            />
                                                            <span
                                                                className={`status-pill ${project.active ? 'is-success' : 'is-muted'}`}>
                                  {project.active ? 'Activo' : 'Inactivo'}
                                </span>
                                                        </label>
                                                    </td>
                                                    <td>
                                                        <button type="button" className="secondary"
                                                                onClick={() => void updateProject(project)}>
                                                            Guardar
                                                        </button>
                                                    </td>
                                                </tr>
                                            ))
                                        )}
                                        </tbody>
                                    </table>
                                </div>
                            </Panel>
                        </div>
                    )}

                    {activeTab === 'hierarchy' && isAdmin && (
                        <div className="dashboard-stack">
                            <Panel
                                eyebrow="Organización"
                                title="Crear relación jerárquica"
                                description="Vincula líderes y subordinados con una lectura visual más limpia."
                            >
                                <form className="form-grid grid-3" onSubmit={createHierarchyLink}>
                                    <label className="field">
                                        <span>Superior</span>
                                        <select
                                            value={selectedSuperiorId}
                                            onChange={(e) => setSelectedSuperiorId(e.target.value)}
                                            required
                                        >
                                            <option value="">Seleccionar superior</option>
                                            {allUsers.map((currentUser) => (
                                                <option key={currentUser.id} value={currentUser.id}>
                                                    {currentUser.employeeNumber} - {currentUser.fullName}
                                                </option>
                                            ))}
                                        </select>
                                    </label>

                                    <label className="field">
                                        <span>Subordinado</span>
                                        <select
                                            value={selectedSubordinateId}
                                            onChange={(e) => setSelectedSubordinateId(e.target.value)}
                                            required
                                        >
                                            <option value="">Seleccionar subordinado</option>
                                            {allUsers.map((currentUser) => (
                                                <option key={currentUser.id} value={currentUser.id}>
                                                    {currentUser.employeeNumber} - {currentUser.fullName}
                                                </option>
                                            ))}
                                        </select>
                                    </label>

                                    <button type="submit">Crear enlace</button>
                                </form>
                            </Panel>

                            <Panel
                                eyebrow="Mapa actual"
                                title="Relaciones vigentes"
                                description="Una vista directa de la estructura actual de supervisión."
                            >
                                <div className="table-shell">
                                    <table>
                                        <thead>
                                        <tr>
                                            <th>Superior</th>
                                            <th>Subordinado</th>
                                            <th>Creado</th>
                                            <th>Acción</th>
                                        </tr>
                                        </thead>
                                        <tbody>
                                        {hierarchyLinks.length === 0 ? (
                                            <tr>
                                                <td colSpan={4} className="table-empty">
                                                    No existen relaciones jerárquicas definidas.
                                                </td>
                                            </tr>
                                        ) : (
                                            hierarchyLinks.map((link) => (
                                                <tr key={link.id}>
                                                    <td>
                                                        {link.superiorEmployeeNumber} - {link.superiorName}
                                                    </td>
                                                    <td>
                                                        {link.subordinateEmployeeNumber} - {link.subordinateName}
                                                    </td>
                                                    <td>{formatDateTime(link.createdAt)}</td>
                                                    <td>
                                                        <button type="button" className="ghost"
                                                                onClick={() => void deleteHierarchyLink(link.id)}>
                                                            Eliminar
                                                        </button>
                                                    </td>
                                                </tr>
                                            ))
                                        )}
                                        </tbody>
                                    </table>
                                </div>
                            </Panel>
                        </div>
                    )}

                    {activeTab === 'audit' && isAdmin && (
                        <div className="dashboard-stack">
                            <Panel
                                eyebrow="Reglas de seguimiento"
                                title="Configuración de auditoría"
                                description="Activa o desactiva eventos con tarjetas más legibles y mejor feedback."
                                actions={
                                    <button type="button" className="secondary" onClick={() => void saveAuditConfig()}>
                                        Guardar configuración
                                    </button>
                                }
                            >
                                <div className="toggle-grid">
                                    {auditConfigs.map((config) => (
                                        <label key={config.id}
                                               className={`toggle-card ${config.enabled ? 'selected' : ''}`}>
                                            <input
                                                type="checkbox"
                                                checked={config.enabled}
                                                onChange={(e) => updateAuditConfigEnabled(config.id, e.target.checked)}
                                            />
                                            <span className="toggle-title">{config.displayName}</span>
                                            <small>
                                                {config.enabled ? 'Se registrará en la traza de auditoría.' : 'No se incluirá por ahora.'}
                                            </small>
                                        </label>
                                    ))}
                                </div>
                            </Panel>

                            <Panel
                                eyebrow="Trazabilidad"
                                title="Eventos de auditoría"
                                description={`Consulta el historial del período ${auditDateRangeLabel}.`}
                                actions={
                                    <div className="filter-bar">
                                        <label className="field compact-field">
                                            <span>Desde</span>
                                            <input type="date" value={auditFromDate}
                                                   onChange={(e) => setAuditFromDate(e.target.value)}/>
                                        </label>
                                        <label className="field compact-field">
                                            <span>Hasta</span>
                                            <input type="date" value={auditToDate}
                                                   onChange={(e) => setAuditToDate(e.target.value)}/>
                                        </label>
                                        <button type="button" className="secondary"
                                                onClick={() => void refreshAuditEvents()}>
                                            Cargar eventos
                                        </button>
                                    </div>
                                }
                            >
                                <div className="table-shell">
                                    <table>
                                        <thead>
                                        <tr>
                                            <th>Fecha</th>
                                            <th>Tipo</th>
                                            <th>Empleado</th>
                                            <th>Descripción</th>
                                            <th>IP</th>
                                        </tr>
                                        </thead>
                                        <tbody>
                                        {auditEvents.length === 0 ? (
                                            <tr>
                                                <td colSpan={5} className="table-empty">
                                                    No hay eventos cargados para este rango.
                                                </td>
                                            </tr>
                                        ) : (
                                            auditEvents.map((event) => (
                                                <tr key={event.id}>
                                                    <td>{formatDateTime(event.createdAt)}</td>
                                                    <td>{event.eventType}</td>
                                                    <td>{event.employeeNumber ?? '—'}</td>
                                                    <td>{event.description ?? '—'}</td>
                                                    <td>{event.ipAddress ?? '—'}</td>
                                                </tr>
                                            ))
                                        )}
                                        </tbody>
                                    </table>
                                </div>
                            </Panel>
                        </div>
                    )}

                    {activeTab === 'settings' && isAdmin && weeklyConfig && (
                        <div className="dashboard-stack">
                            <Panel
                                eyebrow="Reglas globales"
                                title="Configuración de horas"
                                description="Define umbrales con más claridad visual y menos fricción."
                            >
                                <form className="form-grid grid-3" onSubmit={saveWeeklyConfig}>
                                    <label className="field">
                                        <span>Horas objetivo semanal</span>
                                        <input
                                            type="number"
                                            step="0.5"
                                            value={weeklyConfig.targetHours}
                                            onChange={(e) =>
                                                setWeeklyConfig((prev) =>
                                                    prev ? {...prev, targetHours: Number(e.target.value)} : prev,
                                                )
                                            }
                                        />
                                    </label>

                                    <label className="field">
                                        <span>Máximo diario</span>
                                        <input
                                            type="number"
                                            step="0.5"
                                            value={weeklyConfig.dailyMaxHours}
                                            onChange={(e) =>
                                                setWeeklyConfig((prev) =>
                                                    prev ? {...prev, dailyMaxHours: Number(e.target.value)} : prev,
                                                )
                                            }
                                        />
                                    </label>

                                    <label className="toggle-summary">
                                        <span>Avisar si falta objetivo</span>
                                        <div className="toggle-summary-box">
                                            <input
                                                type="checkbox"
                                                checked={weeklyConfig.warnOnExceed}
                                                onChange={(e) =>
                                                    setWeeklyConfig((prev) =>
                                                        prev ? {...prev, warnOnExceed: e.target.checked} : prev,
                                                    )
                                                }
                                            />
                                            <small>
                                                {weeklyConfig.warnOnExceed
                                                    ? 'Se avisará cuando la semana quede por debajo del objetivo.'
                                                    : 'No se avisará cuando la semana quede por debajo del objetivo.'}
                                            </small>
                                        </div>
                                    </label>

                                    <button type="submit">Guardar configuración</button>
                                </form>
                            </Panel>
                        </div>
                    )}

                    {activeTab === 'reports' && isAdmin && (
                        <div className="dashboard-stack">
                            <Panel
                                eyebrow="Exportación"
                                title="Descargar reporte"
                                description="Elige formato, selecciona secciones y genera la salida que necesites."
                                actions={
                                    <button type="button" data-testid="report-download"
                                            onClick={() => void exportReport()}>
                                        Descargar {reportFormat.toUpperCase()}
                                    </button>
                                }
                            >
                                <div className="report-grid">
                                    <div className="format-grid">
                                        <button
                                            type="button"
                                            data-testid="report-format-xlsx"
                                            className={`format-card ${reportFormat === 'xlsx' ? 'selected' : ''}`}
                                            onClick={() => setReportFormat('xlsx')}
                                        >
                                            <span>📊</span>
                                            <strong>Excel (XLSX)</strong>
                                            <small>Ideal para análisis, filtros y postproceso.</small>
                                        </button>
                                        <button
                                            type="button"
                                            data-testid="report-format-pdf"
                                            className={`format-card ${reportFormat === 'pdf' ? 'selected' : ''}`}
                                            onClick={() => setReportFormat('pdf')}
                                        >
                                            <span>🧾</span>
                                            <strong>PDF</strong>
                                            <small>Perfecto para entregar, compartir o imprimir.</small>
                                        </button>
                                    </div>

                                    <div className="toggle-grid">
                                        {(Object.keys(sections) as Array<keyof ExportSections>).map((key) => (
                                            <label key={key}
                                                   className={`toggle-card ${sections[key] ? 'selected' : ''}`}>
                                                <input
                                                    type="checkbox"
                                                    checked={sections[key]}
                                                    onChange={(e) => setSections((prev) => ({
                                                        ...prev,
                                                        [key]: e.target.checked
                                                    }))}
                                                />
                                                <span className="toggle-title">
                          {exportSectionMeta[key].icon} {exportSectionMeta[key].label}
                        </span>
                                                <small>{exportSectionMeta[key].description}</small>
                                            </label>
                                        ))}
                                    </div>
                                </div>
                            </Panel>

                            <Panel
                                eyebrow="Carga masiva"
                                title="Importaciones CSV"
                                description="Mantén el catálogo vivo desde archivos sin salir del workspace."
                            >
                                <div className="imports-grid">
                                    <label className="upload-card">
                                        <span className="toggle-title">👥 Importar usuarios</span>
                                        <small>Selecciona un CSV para crear o actualizar usuarios.</small>
                                        <input
                                            type="file"
                                            accept=".csv"
                                            onChange={(e) => void importUsersCsv(e.target.files?.[0])}
                                        />
                                    </label>

                                    <label className="upload-card">
                                        <span className="toggle-title">📁 Importar proyectos</span>
                                        <small>Sube un CSV con catálogo y ajustes de proyectos.</small>
                                        <input
                                            type="file"
                                            accept=".csv"
                                            onChange={(e) => void importProjectsCsv(e.target.files?.[0])}
                                        />
                                    </label>
                                </div>
                            </Panel>
                        </div>
                    )}
                </div>
            </section>

            <div className="feedback-stack">
                {warnings.length > 0 ? (
                    <section className="toast warning-tone" role="status" data-testid="toast-warning">
                        <strong>Advertencias</strong>
                        <ul>
                            {warnings.map((warning) => (
                                <li key={warning}>{warning}</li>
                            ))}
                        </ul>
                    </section>
                ) : null}

                {error ? (
                    <div className="toast error-tone" role="alert" data-testid="toast-error">
                        {error}
                    </div>
                ) : null}
                {info ? (
                    <div className="toast info-tone" role="status" data-testid="toast-info">
                        {info}
                    </div>
                ) : null}
            </div>

            {changingPassword ? (
                <ChangePasswordDialog
                    token={token}
                    onClose={() => setChangingPassword(false)}
                    onDone={setInfo}
                    onError={setError}
                />
            ) : null}
        </main>
    );
}

export default App;
