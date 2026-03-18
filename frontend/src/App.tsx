import { useEffect, useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import './App.css';
import { apiRequest } from './api';
import { API_BASE_URL } from './config';
import type {
  AuditConfig,
  AuditEvent,
  EntryLine,
  HierarchyLinkDto,
  LoginResponse,
  PageResponse,
  ProjectDto,
  SaveEntriesResponse,
  TimeEntryDto,
  ReportFormat,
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
  | 'users'
  | 'projects'
  | 'hierarchy'
  | 'audit'
  | 'settings'
  | 'reports';

type NewUserForm = {
  employeeNumber: string;
  email: string;
  firstName: string;
  lastName: string;
  systemRole: 'ADMIN' | 'USER';
};

type NewProjectForm = {
  code: string;
  name: string;
  description: string;
  weeklyTargetHoursOverride: string;
};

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

const emptyLine = (): EntryLine => ({
  projectId: '',
  entryDate: new Date().toISOString().slice(0, 10),
  hours: 8,
  notes: '',
});

function App() {
  const [token, setToken] = useState('');
  const [user, setUser] = useState<UserDto | null>(null);
  const [activeTab, setActiveTab] = useState<TabKey>('overview');
  const [hasSubordinates, setHasSubordinates] = useState(false);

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

  const [lines, setLines] = useState<EntryLine[]>([emptyLine()]);
  const [warnings, setWarnings] = useState<string[]>([]);

  const [fromDate, setFromDate] = useState(new Date().toISOString().slice(0, 10));
  const [toDate, setToDate] = useState(new Date().toISOString().slice(0, 10));
  const [auditFromDate, setAuditFromDate] = useState(new Date().toISOString().slice(0, 10));
  const [auditToDate, setAuditToDate] = useState(new Date().toISOString().slice(0, 10));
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

  const isManagerOrAdmin = useMemo(
    () => user?.systemRole === 'ADMIN' || hasSubordinates,
    [hasSubordinates, user],
  );
  const isAdmin = user?.systemRole === 'ADMIN';

  useEffect(() => {
    const savedToken = localStorage.getItem('imputeitor_token');
    if (!savedToken) return;
    setToken(savedToken);
    void hydrateSession(savedToken);
  }, []);

  useEffect(() => {
    if (!token) return;
    void loadInitialData(token);
  }, [token, fromDate, toDate, user?.systemRole]);

  async function hydrateSession(currentToken: string) {
    try {
      const me = await apiRequest<UserDto>('/api/auth/me', 'GET', currentToken);
      setUser(me);
    } catch {
      doLogout();
    }
  }

  async function loadInitialData(currentToken: string) {
    try {
      const [projectData, entriesData, subordinateFlag, usersAllData, statsData] = await Promise.all([
        apiRequest<ProjectDto[]>('/api/projects', 'GET', currentToken),
        apiRequest<TimeEntryDto[]>(
          `/api/time-entries/my?from=${fromDate}&to=${toDate}`,
          'GET',
          currentToken,
        ),
        apiRequest<boolean>('/api/users/has-subordinates', 'GET', currentToken),
        apiRequest<UserDto[]>('/api/users/all', 'GET', currentToken),
        apiRequest<UserStatsDto>('/api/users/stats?windowMinutes=5', 'GET', currentToken),
      ]);
      setProjects(projectData);
      setMyEntries(entriesData);
      setHasSubordinates(subordinateFlag);
      setAllUsers(usersAllData);
      setUserStats(statsData);

      if (user?.systemRole === 'ADMIN') {
        await loadAdminData(currentToken);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error cargando datos iniciales');
    }
  }

  async function loadAdminData(currentToken: string) {
    const [userPage, projectsAdmin, links, cfg, auditCfg] = await Promise.all([
      apiRequest<PageResponse<UserDto>>('/api/users?size=200&sort=employeeNumber,asc', 'GET', currentToken),
      apiRequest<ProjectDto[]>('/api/projects/all', 'GET', currentToken),
      apiRequest<HierarchyLinkDto[]>('/api/hierarchy', 'GET', currentToken),
      apiRequest<WeeklyTargetConfigDto>('/api/projects/config', 'GET', currentToken),
      apiRequest<AuditConfig[]>('/api/audit/config', 'GET', currentToken),
    ]);

    setUsers(userPage.content ?? []);
    setAllProjects(projectsAdmin);
    setHierarchyLinks(links);
    setWeeklyConfig(cfg);
    setAuditConfigs(auditCfg);
  }

  async function handleLogin(e: FormEvent) {
    e.preventDefault();
    setError('');
    setInfo('');
    setLoading(true);
    try {
      const login = await apiRequest<LoginResponse>('/api/auth/login', 'POST', undefined, {
        employeeNumber,
        password,
      });
      localStorage.setItem('imputeitor_token', login.token);
      setToken(login.token);
      setUser(login.user);
      setActiveTab('overview');
      setInfo('Sesion iniciada correctamente');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo iniciar sesion');
    } finally {
      setLoading(false);
    }
  }

  async function refreshMyEntries() {
    if (!token) return;
    const data = await apiRequest<TimeEntryDto[]>(
      `/api/time-entries/my?from=${fromDate}&to=${toDate}`,
      'GET',
      token,
    );
    setMyEntries(data);
  }

  async function refreshAuditEvents() {
    if (!token || !isAdmin) return;

    const fromIso = new Date(`${auditFromDate}T00:00:00`).toISOString();
    const toIso = new Date(`${auditToDate}T23:59:59`).toISOString();
    const page = await apiRequest<PageResponse<AuditEvent>>(
      `/api/audit/events?from=${encodeURIComponent(fromIso)}&to=${encodeURIComponent(toIso)}&size=50&sort=createdAt,desc`,
      'GET',
      token,
    );
    setAuditEvents(page.content ?? []);
  }

  async function submitEntries(e: FormEvent) {
    e.preventDefault();
    if (!token) return;
    setError('');
    setInfo('');
    setWarnings([]);
    setLoading(true);

    try {
      const payload = {
        entries: lines.map((line) => ({
          ...line,
          hours: Number(line.hours),
        })),
      };
      const result = await apiRequest<SaveEntriesResponse>(
        '/api/time-entries',
        'POST',
        token,
        payload,
      );
      setWarnings(result.warnings.map((w) => w.message));
      setLines([emptyLine()]);
      await refreshMyEntries();
      setInfo(`Se guardaron ${result.saved.length} imputaciones`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudieron guardar las imputaciones');
    } finally {
      setLoading(false);
    }
  }

  async function exportReport() {
    if (!token) return;

    setError('');
    setInfo('');
    try {
      const response = await fetch(
        `${API_BASE_URL}/api/reports/export?from=${fromDate}&to=${toDate}&format=${reportFormat}`,
        {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            Authorization: `Bearer ${token}`,
          },
          body: JSON.stringify(sections),
        },
      );

      if (!response.ok) {
        throw new Error(`Error exportando reporte (${response.status})`);
      }

      const blob = await response.blob();
      const url = window.URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `reporte_${fromDate}_${toDate}.${reportFormat}`;
      a.click();
      window.URL.revokeObjectURL(url);
      setInfo('Reporte exportado correctamente');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo exportar el reporte');
    }
  }

  async function createUser(e: FormEvent) {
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
      setError(err instanceof Error ? err.message : 'No se pudo crear el usuario');
    }
  }

  async function updateUser(u: UserDto) {
    if (!token || !isAdmin) return;
    setError('');
    setInfo('');

    try {
      await apiRequest<UserDto>(`/api/users/${u.id}`, 'PUT', token, {
        email: u.email,
        firstName: u.firstName,
        lastName: u.lastName,
        systemRole: u.systemRole,
        active: u.active,
      });
      await loadAdminData(token);
      setInfo(`Usuario ${u.employeeNumber} actualizado`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo actualizar el usuario');
    }
  }

  async function resetUserPassword(userId: string) {
    if (!token || !isAdmin) return;
    setError('');
    setInfo('');

    try {
      await apiRequest<void>(`/api/users/${userId}/reset-password`, 'POST', token);
      setInfo('Contrasena del usuario reseteada');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo resetear la contrasena');
    }
  }

  async function createProject(e: FormEvent) {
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
      setError(err instanceof Error ? err.message : 'No se pudo crear el proyecto');
    }
  }

  async function updateProject(p: ProjectDto) {
    if (!token || !isAdmin) return;
    setError('');
    setInfo('');

    try {
      await apiRequest<ProjectDto>(`/api/projects/${p.id}`, 'PUT', token, {
        name: p.name,
        description: p.description,
        active: p.active,
        weeklyTargetHoursOverride:
          p.weeklyTargetHoursOverride !== undefined ? Number(p.weeklyTargetHoursOverride) : null,
      });
      await loadAdminData(token);
      setInfo(`Proyecto ${p.code} actualizado`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo actualizar el proyecto');
    }
  }

  async function createHierarchyLink(e: FormEvent) {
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
      setInfo('Relacion de jerarquia creada');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo crear el enlace de jerarquia');
    }
  }

  async function deleteHierarchyLink(id: string) {
    if (!token || !isAdmin) return;
    setError('');
    setInfo('');

    try {
      await apiRequest<void>(`/api/hierarchy/links/${id}`, 'DELETE', token);
      await loadAdminData(token);
      setInfo('Relacion eliminada');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo eliminar la relacion');
    }
  }

  async function saveWeeklyConfig(e: FormEvent) {
    e.preventDefault();
    if (!token || !isAdmin || !weeklyConfig) return;
    setError('');
    setInfo('');

    try {
      const updated = await apiRequest<WeeklyTargetConfigDto>(
        '/api/projects/config',
        'PUT',
        token,
        weeklyConfig,
      );
      setWeeklyConfig(updated);
      setInfo('Configuracion semanal actualizada');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo actualizar la configuracion');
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
      setInfo('Configuracion de auditoria actualizada');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo actualizar la auditoria');
    }
  }

  async function uploadCsv(endpoint: '/api/users/bulk-import' | '/api/projects/bulk-import', file: File) {
    if (!token || !isAdmin) return;
    const formData = new FormData();
    formData.append('file', file);

    const response = await fetch(`${API_BASE_URL}${endpoint}`, {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${token}`,
      },
      body: formData,
    });

    if (!response.ok) {
      const text = await response.text();
      throw new Error(text || `Error importando archivo (${response.status})`);
    }
  }

  function doLogout() {
    localStorage.removeItem('imputeitor_token');
    setToken('');
    setUser(null);
    setLines([emptyLine()]);
    setWarnings([]);
  }

  const tabs: Array<{ key: TabKey; label: string; adminOnly?: boolean }> = [
    { key: 'overview', label: 'Resumen' },
    { key: 'time', label: 'Imputaciones' },
    { key: 'reports', label: 'Reportes' },
    { key: 'users', label: 'Usuarios', adminOnly: true },
    { key: 'projects', label: 'Proyectos', adminOnly: true },
    { key: 'hierarchy', label: 'Jerarquia', adminOnly: true },
    { key: 'audit', label: 'Auditoria', adminOnly: true },
    { key: 'settings', label: 'Configuracion', adminOnly: true },
  ];

  if (!token || !user) {
    return (
      <main className="container login-container">
        <h1>Sistema de Imputacion de Horas</h1>
        <p>Inicia sesion con tu numero de empleado</p>
        <form onSubmit={handleLogin} className="card form-grid">
          <label>
            Numero de empleado
            <input
              value={employeeNumber}
              onChange={(e) => setEmployeeNumber(e.target.value)}
              required
            />
          </label>
          <label>
            Contrasena
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
            />
          </label>
          <button type="submit" disabled={loading}>
            {loading ? 'Entrando...' : 'Entrar'}
          </button>
        </form>
        {error && <p className="error">{error}</p>}
      </main>
    );
  }

  return (
    <main className="container">
      <header className="top-bar">
        <div>
          <h1>Programa de Imputacion</h1>
          <p>
            {user.fullName} ({user.employeeNumber}) - {user.systemRole}
          </p>
        </div>
        <button onClick={doLogout}>
          Cerrar sesion
        </button>
      </header>

      <section className="dashboard-grid">
        <aside className="sidebar card">
          {tabs
            .filter((tab) => {
              if (tab.key === 'reports' && !isManagerOrAdmin) return false;
              return !tab.adminOnly || isAdmin;
            })
            .map((tab) => (
              <button
                key={tab.key}
                className={`tab-btn ${activeTab === tab.key ? 'active' : ''}`}
                onClick={() => setActiveTab(tab.key)}
              >
                {tab.label}
              </button>
            ))}
        </aside>

        <div className="content-area">
          {activeTab === 'overview' && (
            <section className="card">
              <h2>Backoffice</h2>
              <div className="kpi-grid">
                <article className="kpi-card">
                  <strong>{projects.length}</strong>
                  <span>Proyectos activos</span>
                </article>
                <article className="kpi-card">
                  <strong>{myEntries.length}</strong>
                  <span>Imputaciones en rango</span>
                </article>
                <article className="kpi-card">
                  <strong>{userStats.activeNow}</strong>
                  <span>Usuarios activos ({userStats.windowMinutes} min)</span>
                </article>
                <article className="kpi-card">
                  <strong>{userStats.totalRegistered}</strong>
                  <span>Usuarios registrados</span>
                </article>
                <article className="kpi-card">
                  <strong>{isAdmin ? hierarchyLinks.length : 0}</strong>
                  <span>Relaciones jerarquicas</span>
                </article>
              </div>
              <p>
                Usa el menu lateral para gestionar usuarios, proyectos, jerarquia, auditoria,
                configuraciones y reportes de la aplicacion.
              </p>
            </section>
          )}

          {activeTab === 'time' && (
            <>
              <section className="card">
                <h2>Nueva imputacion</h2>
                <form onSubmit={submitEntries} className="form-grid">
                  {lines.map((line, idx) => (
                    <div key={idx} className="line-row">
                      <select
                        value={line.projectId}
                        onChange={(e) => {
                          const clone = [...lines];
                          clone[idx].projectId = e.target.value;
                          setLines(clone);
                        }}
                        required
                      >
                        <option value="">Selecciona proyecto</option>
                        {projects.map((project) => (
                          <option key={project.id} value={project.id}>
                            {project.name} ({project.code})
                          </option>
                        ))}
                      </select>
                      <input
                        type="date"
                        value={line.entryDate}
                        onChange={(e) => {
                          const clone = [...lines];
                          clone[idx].entryDate = e.target.value;
                          setLines(clone);
                        }}
                        required
                      />
                      <input
                        type="number"
                        min="0"
                        max="24"
                        step="0.5"
                        value={line.hours}
                        onChange={(e) => {
                          const clone = [...lines];
                          clone[idx].hours = Number(e.target.value);
                          setLines(clone);
                        }}
                        required
                      />
                      <input
                        placeholder="Notas"
                        value={line.notes ?? ''}
                        onChange={(e) => {
                          const clone = [...lines];
                          clone[idx].notes = e.target.value;
                          setLines(clone);
                        }}
                      />
                      <button
                        type="button"
                        onClick={() => setLines(lines.filter((_, i) => i !== idx))}
                        disabled={lines.length === 1}
                      >
                        Eliminar
                      </button>
                    </div>
                  ))}

                  <div className="actions">
                    <button type="button" onClick={() => setLines([...lines, emptyLine()])}>
                      + Agregar fila
                    </button>
                    <button type="submit" disabled={loading}>
                      Guardar imputaciones
                    </button>
                  </div>
                </form>
              </section>

              <section className="card">
                <h2>Mis imputaciones</h2>
                <div className="date-filters">
                  <input type="date" value={fromDate} onChange={(e) => setFromDate(e.target.value)} />
                  <input type="date" value={toDate} onChange={(e) => setToDate(e.target.value)} />
                  <button onClick={() => void refreshMyEntries()}>Actualizar</button>
                </div>
                <table>
                  <thead>
                    <tr>
                      <th>Fecha</th>
                      <th>Proyecto</th>
                      <th>Horas</th>
                      <th>Notas</th>
                    </tr>
                  </thead>
                  <tbody>
                    {myEntries.map((entry) => (
                      <tr key={entry.id}>
                        <td>{entry.entryDate}</td>
                        <td>{projects.find((p) => p.id === entry.projectId)?.name ?? entry.projectId}</td>
                        <td>{entry.hours}</td>
                        <td>{entry.notes ?? '-'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </section>
            </>
          )}

          {activeTab === 'users' && isAdmin && (
            <>
              <section className="card">
                <h2>Crear usuario</h2>
                <form className="form-grid grid-5" onSubmit={createUser}>
                  <input
                    placeholder="Numero empleado"
                    value={newUser.employeeNumber}
                    onChange={(e) => setNewUser((prev) => ({ ...prev, employeeNumber: e.target.value }))}
                    required
                  />
                  <input
                    placeholder="Email"
                    type="email"
                    value={newUser.email}
                    onChange={(e) => setNewUser((prev) => ({ ...prev, email: e.target.value }))}
                    required
                  />
                  <input
                    placeholder="Nombre"
                    value={newUser.firstName}
                    onChange={(e) => setNewUser((prev) => ({ ...prev, firstName: e.target.value }))}
                  />
                  <input
                    placeholder="Apellido"
                    value={newUser.lastName}
                    onChange={(e) => setNewUser((prev) => ({ ...prev, lastName: e.target.value }))}
                  />
                  <select
                    value={newUser.systemRole}
                    onChange={(e) =>
                      setNewUser((prev) => ({ ...prev, systemRole: e.target.value as 'ADMIN' | 'USER' }))
                    }
                  >
                    <option value="USER">USER</option>
                    <option value="ADMIN">ADMIN</option>
                  </select>
                  <button type="submit">Crear usuario</button>
                </form>
              </section>

              <section className="card">
                <h2>Gestion de usuarios</h2>
                <table>
                  <thead>
                    <tr>
                      <th>Empleado</th>
                      <th>Email</th>
                      <th>Nombre</th>
                      <th>Rol</th>
                      <th>Activo</th>
                      <th>Acciones</th>
                    </tr>
                  </thead>
                  <tbody>
                    {users.map((u) => (
                      <tr key={u.id}>
                        <td>{u.employeeNumber}</td>
                        <td>
                          <input
                            value={u.email}
                            onChange={(e) =>
                              setUsers((prev) =>
                                prev.map((item) =>
                                  item.id === u.id ? { ...item, email: e.target.value } : item,
                                ),
                              )
                            }
                          />
                        </td>
                        <td>
                          <input
                            value={u.fullName}
                            onChange={(e) => {
                              const [firstName, ...rest] = e.target.value.split(' ');
                              setUsers((prev) =>
                                prev.map((item) =>
                                  item.id === u.id
                                    ? {
                                        ...item,
                                        firstName,
                                        lastName: rest.join(' '),
                                        fullName: e.target.value,
                                      }
                                    : item,
                                ),
                              );
                            }}
                          />
                        </td>
                        <td>
                          <select
                            value={u.systemRole}
                            onChange={(e) =>
                              setUsers((prev) =>
                                prev.map((item) =>
                                  item.id === u.id
                                    ? { ...item, systemRole: e.target.value as 'ADMIN' | 'USER' }
                                    : item,
                                ),
                              )
                            }
                          >
                            <option value="USER">USER</option>
                            <option value="ADMIN">ADMIN</option>
                          </select>
                        </td>
                        <td>
                          <input
                            type="checkbox"
                            checked={u.active}
                            onChange={(e) =>
                              setUsers((prev) =>
                                prev.map((item) =>
                                  item.id === u.id ? { ...item, active: e.target.checked } : item,
                                ),
                              )
                            }
                          />
                        </td>
                        <td className="actions">
                          <button type="button" onClick={() => void updateUser(u)}>
                            Guardar
                          </button>
                          <button type="button" onClick={() => void resetUserPassword(u.id)}>
                            Reset pass
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </section>
            </>
          )}

          {activeTab === 'projects' && isAdmin && (
            <>
              <section className="card">
                <h2>Crear proyecto</h2>
                <form className="form-grid grid-4" onSubmit={createProject}>
                  <input
                    placeholder="Codigo"
                    value={newProject.code}
                    onChange={(e) => setNewProject((prev) => ({ ...prev, code: e.target.value }))}
                    required
                  />
                  <input
                    placeholder="Nombre"
                    value={newProject.name}
                    onChange={(e) => setNewProject((prev) => ({ ...prev, name: e.target.value }))}
                    required
                  />
                  <input
                    placeholder="Descripcion"
                    value={newProject.description}
                    onChange={(e) => setNewProject((prev) => ({ ...prev, description: e.target.value }))}
                  />
                  <input
                    placeholder="Horas objetivo (opcional)"
                    type="number"
                    step="0.5"
                    value={newProject.weeklyTargetHoursOverride}
                    onChange={(e) =>
                      setNewProject((prev) => ({ ...prev, weeklyTargetHoursOverride: e.target.value }))
                    }
                  />
                  <button type="submit">Crear proyecto</button>
                </form>
              </section>

              <section className="card">
                <h2>Gestion de proyectos</h2>
                <table>
                  <thead>
                    <tr>
                      <th>Codigo</th>
                      <th>Nombre</th>
                      <th>Descripcion</th>
                      <th>Activo</th>
                      <th>Acciones</th>
                    </tr>
                  </thead>
                  <tbody>
                    {allProjects.map((p) => (
                      <tr key={p.id}>
                        <td>{p.code}</td>
                        <td>
                          <input
                            value={p.name}
                            onChange={(e) =>
                              setAllProjects((prev) =>
                                prev.map((item) =>
                                  item.id === p.id ? { ...item, name: e.target.value } : item,
                                ),
                              )
                            }
                          />
                        </td>
                        <td>
                          <input
                            value={p.description ?? ''}
                            onChange={(e) =>
                              setAllProjects((prev) =>
                                prev.map((item) =>
                                  item.id === p.id ? { ...item, description: e.target.value } : item,
                                ),
                              )
                            }
                          />
                        </td>
                        <td>
                          <input
                            type="checkbox"
                            checked={p.active}
                            onChange={(e) =>
                              setAllProjects((prev) =>
                                prev.map((item) =>
                                  item.id === p.id ? { ...item, active: e.target.checked } : item,
                                ),
                              )
                            }
                          />
                        </td>
                        <td>
                          <button type="button" onClick={() => void updateProject(p)}>
                            Guardar
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </section>
            </>
          )}

          {activeTab === 'hierarchy' && isAdmin && (
            <>
              <section className="card">
                <h2>Crear relacion jerarquica</h2>
                <form className="form-grid grid-3" onSubmit={createHierarchyLink}>
                  <select
                    value={selectedSuperiorId}
                    onChange={(e) => setSelectedSuperiorId(e.target.value)}
                    required
                  >
                    <option value="">Seleccionar superior</option>
                    {allUsers.map((u) => (
                      <option key={u.id} value={u.id}>
                        {u.employeeNumber} - {u.fullName}
                      </option>
                    ))}
                  </select>
                  <select
                    value={selectedSubordinateId}
                    onChange={(e) => setSelectedSubordinateId(e.target.value)}
                    required
                  >
                    <option value="">Seleccionar subordinado</option>
                    {allUsers.map((u) => (
                      <option key={u.id} value={u.id}>
                        {u.employeeNumber} - {u.fullName}
                      </option>
                    ))}
                  </select>
                  <button type="submit">Crear enlace</button>
                </form>
              </section>

              <section className="card">
                <h2>Relaciones actuales</h2>
                <table>
                  <thead>
                    <tr>
                      <th>Superior</th>
                      <th>Subordinado</th>
                      <th>Creado</th>
                      <th>Accion</th>
                    </tr>
                  </thead>
                  <tbody>
                    {hierarchyLinks.map((link) => (
                      <tr key={link.id}>
                        <td>
                          {link.superiorEmployeeNumber} - {link.superiorName}
                        </td>
                        <td>
                          {link.subordinateEmployeeNumber} - {link.subordinateName}
                        </td>
                        <td>{new Date(link.createdAt).toLocaleString()}</td>
                        <td>
                          <button type="button" onClick={() => void deleteHierarchyLink(link.id)}>
                            Eliminar
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </section>
            </>
          )}

          {activeTab === 'audit' && isAdmin && (
            <>
              <section className="card">
                <h2>Configuracion de auditoria</h2>
                <div className="audit-config-grid">
                  {auditConfigs.map((cfg) => (
                    <label key={cfg.id} className="audit-config-item">
                      <input
                        type="checkbox"
                        checked={cfg.enabled}
                        onChange={(e) =>
                          setAuditConfigs((prev) =>
                            prev.map((item) =>
                              item.id === cfg.id ? { ...item, enabled: e.target.checked } : item,
                            ),
                          )
                        }
                      />
                      <span>{cfg.displayName}</span>
                    </label>
                  ))}
                </div>
                <button onClick={() => void saveAuditConfig()}>Guardar configuracion</button>
              </section>

              <section className="card">
                <h2>Eventos de auditoria</h2>
                <div className="date-filters">
                  <input type="date" value={auditFromDate} onChange={(e) => setAuditFromDate(e.target.value)} />
                  <input type="date" value={auditToDate} onChange={(e) => setAuditToDate(e.target.value)} />
                  <button onClick={() => void refreshAuditEvents()}>Cargar eventos</button>
                </div>
                <table>
                  <thead>
                    <tr>
                      <th>Fecha</th>
                      <th>Tipo</th>
                      <th>Empleado</th>
                      <th>Descripcion</th>
                      <th>IP</th>
                    </tr>
                  </thead>
                  <tbody>
                    {auditEvents.map((event) => (
                      <tr key={event.id}>
                        <td>{new Date(event.createdAt).toLocaleString()}</td>
                        <td>{event.eventType}</td>
                        <td>{event.employeeNumber ?? '-'}</td>
                        <td>{event.description ?? '-'}</td>
                        <td>{event.ipAddress ?? '-'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </section>
            </>
          )}

          {activeTab === 'settings' && isAdmin && weeklyConfig && (
            <section className="card">
              <h2>Configuracion global de horas</h2>
              <form className="form-grid grid-3" onSubmit={saveWeeklyConfig}>
                <label>
                  Horas objetivo semanal
                  <input
                    type="number"
                    step="0.5"
                    value={weeklyConfig.targetHours}
                    onChange={(e) =>
                      setWeeklyConfig((prev) =>
                        prev ? { ...prev, targetHours: Number(e.target.value) } : prev,
                      )
                    }
                  />
                </label>
                <label>
                  Maximo diario
                  <input
                    type="number"
                    step="0.5"
                    value={weeklyConfig.dailyMaxHours}
                    onChange={(e) =>
                      setWeeklyConfig((prev) =>
                        prev ? { ...prev, dailyMaxHours: Number(e.target.value) } : prev,
                      )
                    }
                  />
                </label>
                <label>
                  Advertir al exceder
                  <input
                    type="checkbox"
                    checked={weeklyConfig.warnOnExceed}
                    onChange={(e) =>
                      setWeeklyConfig((prev) =>
                        prev ? { ...prev, warnOnExceed: e.target.checked } : prev,
                      )
                    }
                  />
                </label>
                <button type="submit">Guardar configuracion</button>
              </form>
            </section>
          )}

          {activeTab === 'reports' && isManagerOrAdmin && (
            <section className="card">
              <h2>Exportar reporte</h2>
              <div className="date-filters">
                <label>
                  Formato
                  <select
                    value={reportFormat}
                    onChange={(e) => setReportFormat(e.target.value as ReportFormat)}
                  >
                    <option value="xlsx">Excel (XLSX)</option>
                    <option value="pdf">PDF</option>
                  </select>
                </label>
              </div>
              <div className="checkboxes">
                {Object.entries(sections).map(([key, value]) => (
                  <label key={key}>
                    <input
                      type="checkbox"
                      checked={value}
                      onChange={(e) =>
                        setSections((prev) => ({ ...prev, [key]: e.target.checked }))
                      }
                    />
                    {key}
                  </label>
                ))}
              </div>
              <button onClick={() => void exportReport()}>Descargar reporte</button>

              {isAdmin && (
                <div className="imports-grid">
                  <label>
                    Importar usuarios (CSV)
                    <input
                      type="file"
                      accept=".csv"
                      onChange={async (e) => {
                        const file = e.target.files?.[0];
                        if (!file) return;
                        try {
                          await uploadCsv('/api/users/bulk-import', file);
                          await loadAdminData(token);
                          setInfo('Usuarios importados');
                        } catch (err) {
                          setError(err instanceof Error ? err.message : 'Error importando usuarios');
                        }
                      }}
                    />
                  </label>
                  <label>
                    Importar proyectos (CSV)
                    <input
                      type="file"
                      accept=".csv"
                      onChange={async (e) => {
                        const file = e.target.files?.[0];
                        if (!file) return;
                        try {
                          await uploadCsv('/api/projects/bulk-import', file);
                          await loadAdminData(token);
                          setInfo('Proyectos importados');
                        } catch (err) {
                          setError(err instanceof Error ? err.message : 'Error importando proyectos');
                        }
                      }}
                    />
                  </label>
                </div>
              )}
            </section>
          )}
        </div>
      </section>

      {warnings.length > 0 && (
        <section className="card warnings">
          <h3>Advertencias</h3>
          <ul>
            {warnings.map((w) => (
              <li key={w}>{w}</li>
            ))}
          </ul>
        </section>
      )}

      {error && <p className="error">{error}</p>}
      {info && <p className="info">{info}</p>}
    </main>
  );
}

export default App;
