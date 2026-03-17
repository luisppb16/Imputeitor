import { useEffect, useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import './App.css';
import { apiRequest } from './api';
import { API_BASE_URL } from './config';
import type {
  EntryLine,
  LoginResponse,
  ProjectDto,
  SaveEntriesResponse,
  TimeEntryDto,
  UserDto,
} from './types';

type ExportSections = {
  imputaciones: boolean;
  usuarios: boolean;
  proyectos: boolean;
  auditoria: boolean;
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
  const [hasSubordinates, setHasSubordinates] = useState(false);

  const [employeeNumber, setEmployeeNumber] = useState('');
  const [password, setPassword] = useState('');

  const [projects, setProjects] = useState<ProjectDto[]>([]);
  const [myEntries, setMyEntries] = useState<TimeEntryDto[]>([]);
  const [lines, setLines] = useState<EntryLine[]>([emptyLine()]);
  const [warnings, setWarnings] = useState<string[]>([]);

  const [fromDate, setFromDate] = useState(new Date().toISOString().slice(0, 10));
  const [toDate, setToDate] = useState(new Date().toISOString().slice(0, 10));
  const [sections, setSections] = useState<ExportSections>({
    imputaciones: true,
    usuarios: true,
    proyectos: true,
    auditoria: false,
  });

  const [error, setError] = useState('');
  const [info, setInfo] = useState('');
  const [loading, setLoading] = useState(false);

  const isManagerOrAdmin = useMemo(
    () => user?.systemRole === 'ADMIN' || hasSubordinates,
    [hasSubordinates, user],
  );

  useEffect(() => {
    if (!token) return;
    void loadInitialData(token);
  }, [token]);

  async function loadInitialData(currentToken: string) {
    try {
      const [projectData, entriesData, subordinateFlag] = await Promise.all([
        apiRequest<ProjectDto[]>('/api/projects', 'GET', currentToken),
        apiRequest<TimeEntryDto[]>(
          `/api/time-entries/my?from=${fromDate}&to=${toDate}`,
          'GET',
          currentToken,
        ),
        apiRequest<boolean>('/api/users/has-subordinates', 'GET', currentToken),
      ]);
      setProjects(projectData);
      setMyEntries(entriesData);
      setHasSubordinates(subordinateFlag);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Error cargando datos iniciales');
    }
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
      setToken(login.token);
      setUser(login.user);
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
        `${API_BASE_URL}/api/reports/export?from=${fromDate}&to=${toDate}`,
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
      a.download = `reporte_${fromDate}_${toDate}.xlsx`;
      a.click();
      window.URL.revokeObjectURL(url);
      setInfo('Reporte exportado correctamente');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'No se pudo exportar el reporte');
    }
  }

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
        <button
          onClick={() => {
            setToken('');
            setUser(null);
            setLines([emptyLine()]);
            setWarnings([]);
          }}
        >
          Cerrar sesion
        </button>
      </header>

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

      {isManagerOrAdmin && (
        <section className="card">
          <h2>Exportar reporte (XLSX)</h2>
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
        </section>
      )}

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
