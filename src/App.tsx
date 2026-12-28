import { useCallback, useEffect, useRef, useState } from 'react';
import { Check, ChevronDown, LogOut, RotateCcw, ShieldCheck } from 'lucide-react';
import type {
  ActionResult,
  AdminTab,
  AppView,
  DirectOfficerGrantInput,
  ImplementationPhase,
  LoginEmailInput,
  OfficerRequestInput,
  OfficerTab,
  StudentTab,
  TapRideState,
} from './types/tapride';
import { createInitialState } from './core/seed';
import {
  borrowBike,
  clearScanState,
  grantOfficerAccess,
  grantOfficerByEmail,
  loginPresetStudent,
  loginWithUmyEmail,
  logoutStudent,
  markDemoProgress,
  reportDamageFromHistory,
  requestOfficerAccess,
  resolveDamageTicket,
  restoreSuspendedStudent,
  revokeOfficerAccess,
  rotateStationQr,
  selectOfficerStation,
  setPhase,
  submitUnattendedPhotoReturn,
  tickQrCountdown,
  updateOfficerStation,
  validateAndConsumeScan,
  verifyPhysicalReturn,
} from './core/engine';
import {
  clearPersistedState,
  createSyncBridge,
  loadPersistedState,
  type SyncBridge,
  type SyncMode,
} from './core/sync';
import { StudentApp } from './components/StudentApp';
import { OfficerConsole } from './components/OfficerConsole';
import { AdminDashboard } from './components/AdminDashboard';
import { UnifiedMobileApp } from './components/UnifiedMobileApp';

function readInitialQueryParams(): {
  view: AppView;
  explicitView: boolean;
  phase: ImplementationPhase | null;
} {
  const sp = new URLSearchParams(window.location.search);
  const v = sp.get('view');
  const p = sp.get('phase');
  const isMobileEnv =
    window.innerWidth < 768 ||
    (typeof window.matchMedia === 'function' &&
      window.matchMedia('(display-mode: standalone)').matches);

  if (v === 'mobile' || v === 'split' || v === 'student' || v === 'officer' || v === 'admin') {
    const phase: ImplementationPhase | null = p === 'pilot' || p === 'iot' ? p : null;
    return { view: v, explicitView: true, phase };
  }

  const phase: ImplementationPhase | null = p === 'pilot' || p === 'iot' ? p : null;
  return { view: isMobileEnv ? 'mobile' : 'split', explicitView: false, phase };
}

export function App() {
  const initialQuery = readInitialQueryParams();

  const [state, setState] = useState<TapRideState>(() => {
    const seed = createInitialState();
    const persisted = loadPersistedState();
    const base = persisted
      ? {
          ...persisted,
          officerAccess:
            Array.isArray(persisted.officerAccess) && persisted.officerAccess.length > 0
              ? persisted.officerAccess
              : seed.officerAccess,
        }
      : seed;
    return initialQuery.phase ? setPhase(base, initialQuery.phase) : base;
  });
  const [view, setView] = useState<AppView>(initialQuery.view);
  const [studentTab, setStudentTab] = useState<StudentTab>('borrow');
  const [officerTab, setOfficerTab] = useState<OfficerTab>('qr');
  const [adminTab, setAdminTab] = useState<AdminTab>('overview');
  const [syncMode, setSyncMode] = useState<SyncMode>('local');
  const [stepperOpen, setStepperOpen] = useState(true);
  const [toast, setToast] = useState<string | null>(null);
  const [adminAccount, setAdminAccount] = useState<{ name: string; email: string } | null>(null);
  const [adminEmailInput, setAdminEmailInput] = useState('');
  const [adminLoginError, setAdminLoginError] = useState('');

  const isStandaloneMobile =
    view === 'mobile' &&
    !initialQuery.explicitView &&
    window.innerWidth < 768;

  const syncRef = useRef<SyncBridge | null>(null);
  const toastTimerRef = useRef<number | null>(null);

  const showToast = useCallback((msg: string) => {
    setToast(msg);
    if (toastTimerRef.current !== null) {
      window.clearTimeout(toastTimerRef.current);
    }
    toastTimerRef.current = window.setTimeout(() => {
      setToast(null);
      toastTimerRef.current = null;
    }, 3200);
  }, []);

  useEffect(() => {
    const bridge = createSyncBridge(
      (remoteState) => {
        setState((prev) => (remoteState.updatedAt >= prev.updatedAt ? remoteState : prev));
      },
      (mode) => setSyncMode(mode),
    );
    syncRef.current = bridge;
    return () => {
      bridge.close();
      syncRef.current = null;
      if (toastTimerRef.current !== null) {
        window.clearTimeout(toastTimerRef.current);
      }
    };
  }, []);

  // 1-second dynamic QR rotation countdown (only ticks while tab is visible)
  useEffect(() => {
    const id = window.setInterval(() => {
      if (document.visibilityState === 'hidden') return;
      setState((prev) => tickQrCountdown(prev));
    }, 1000);
    return () => window.clearInterval(id);
  }, []);

  const commitState = useCallback((next: TapRideState, options?: { force?: boolean }) => {
    setState(next);
    syncRef.current?.publish(next, options);
  }, []);

  const handleAction = useCallback(
    (res: ActionResult): ActionResult => {
      if (res.state !== state) {
        commitState(res.state);
      }
      if (res.message) {
        showToast(res.message);
      }
      return res;
    },
    [commitState, showToast, state],
  );

  const handleStudentTabChange = useCallback(
    (tab: StudentTab) => {
      setStudentTab(tab);
      if (tab === 'stock' && !state.demoProgress.checkedStock) {
        commitState(markDemoProgress(state, 'checkedStock'));
      }
    },
    [commitState, state],
  );

  const handleLoginEmail = useCallback(
    (input: LoginEmailInput) => handleAction(loginWithUmyEmail(state, input)),
    [handleAction, state],
  );

  const handleLoginPreset = useCallback(
    (studentId: string) => handleAction(loginPresetStudent(state, studentId)),
    [handleAction, state],
  );

  const handleLogout = useCallback(() => {
    commitState(logoutStudent(state));
    showToast('Berhasil keluar dari akun');
  }, [commitState, showToast, state]);

  const handleSwitchStudent = useCallback(
    (studentId: string) => {
      const res = loginPresetStudent(state, studentId);
      commitState(res.state);
      if (res.message) showToast(res.message);
    },
    [commitState, showToast, state],
  );

  const handleScanToken = useCallback(
    (rawToken: string, method: 'qr' | 'rfid' = 'qr', targetStationId?: string) =>
      handleAction(validateAndConsumeScan(state, rawToken, method, targetStationId)),
    [handleAction, state],
  );

  const handleCancelScanState = useCallback(() => {
    commitState(clearScanState(state));
  }, [commitState, state]);

  const handleBorrowBike = useCallback(
    (bikeId: string, safetyChecked: boolean) =>
      handleAction(borrowBike(state, { bikeId, safetyChecked })),
    [handleAction, state],
  );

  const handleSubmitPhotoReturn = useCallback(
    (stationId: string, photoDataUrl: string | null) =>
      handleAction(submitUnattendedPhotoReturn(state, { stationId, photoDataUrl })),
    [handleAction, state],
  );

  const handleReportDamage = useCallback(
    (historyId: string, issue?: string) =>
      handleAction(reportDamageFromHistory(state, historyId, issue)),
    [handleAction, state],
  );

  const handleSelectStation = useCallback(
    (stationId: string) => {
      commitState(selectOfficerStation(state, stationId));
    },
    [commitState, state],
  );

  const handleVerifyReturn = useCallback(
    (loanId: string, isValid: boolean) => handleAction(verifyPhysicalReturn(state, loanId, isValid)),
    [handleAction, state],
  );

  const handleRotateQrManual = useCallback(
    (stationId: string) => {
      commitState(rotateStationQr(state, stationId, false));
      showToast('Kode QR pos berhasil diperbarui');
    },
    [commitState, showToast, state],
  );

  const handleResolveTicket = useCallback(
    (ticketId: string) => handleAction(resolveDamageTicket(state, ticketId)),
    [handleAction, state],
  );

  const handleRestoreStudent = useCallback(
    (studentId: string) => handleAction(restoreSuspendedStudent(state, studentId)),
    [handleAction, state],
  );

  const handleRequestOfficerAccess = useCallback(
    (input: OfficerRequestInput) => handleAction(requestOfficerAccess(state, input)),
    [handleAction, state],
  );

  const handleGrantOfficerAccess = useCallback(
    (entryId: string, stationId: string) =>
      handleAction(grantOfficerAccess(state, entryId, stationId)),
    [handleAction, state],
  );

  const handleGrantOfficerByEmail = useCallback(
    (input: DirectOfficerGrantInput) => handleAction(grantOfficerByEmail(state, input)),
    [handleAction, state],
  );

  const handleRevokeOfficerAccess = useCallback(
    (entryId: string, note?: string) => handleAction(revokeOfficerAccess(state, entryId, note)),
    [handleAction, state],
  );

  const handleUpdateOfficerStation = useCallback(
    (entryId: string, stationId: string) =>
      handleAction(updateOfficerStation(state, entryId, stationId)),
    [handleAction, state],
  );

  const handlePhaseChange = useCallback(
    (nextPhase: ImplementationPhase) => {
      commitState(setPhase(state, nextPhase));
      showToast(
        nextPhase === 'iot'
          ? 'Beralih ke Tahap 2 · Smart-Lock IoT + QR'
          : 'Beralih ke Tahap 1 · Uji Coba 2 Pos (Software)',
      );
    },
    [commitState, showToast, state],
  );

  const handleReset = useCallback(() => {
    clearPersistedState();
    const fresh = createInitialState();
    commitState(fresh, { force: true });
    setStudentTab('borrow');
    setOfficerTab('qr');
    setAdminTab('overview');
    showToast('Simulasi dikembalikan ke kondisi awal');
  }, [commitState, showToast]);

  const handleOpenWebAdmin = useCallback(() => {
    setView('admin');
    setAdminTab('access');
  }, []);

  const demoSteps = [
    { label: 'Cek Sepeda', done: state.demoProgress.checkedStock },
    { label: 'Scan QR & Pinjam', done: state.demoProgress.borrowedBike },
    { label: 'Kembalikan (QR / Foto)', done: state.demoProgress.returnedBike },
    { label: 'Lapor Rem → Mekanik', done: state.demoProgress.reportedDamage },
    { label: 'Tahap 2 Smart-Lock IoT', done: state.demoProgress.inspectedIot },
  ];
  const completedCount = demoSteps.filter((s) => s.done).length;

  const syncBadgeLabel =
    syncMode === 'cloud'
      ? 'Sinkron Cloud Live'
      : syncMode === 'lan'
        ? 'Sinkron LAN Live'
        : 'Sinkron Multi-Tab';

  const studentNode = (
    <StudentApp
      state={state}
      activeTab={studentTab}
      onTabChange={handleStudentTabChange}
      onLoginEmail={handleLoginEmail}
      onLoginPreset={handleLoginPreset}
      onLogout={handleLogout}
      onSwitchStudent={handleSwitchStudent}
      onScanToken={handleScanToken}
      onCancelScanState={handleCancelScanState}
      onBorrowBike={handleBorrowBike}
      onSubmitPhotoReturn={handleSubmitPhotoReturn}
      onReportDamage={handleReportDamage}
      onNotify={showToast}
    />
  );

  const officerNode = (
    <OfficerConsole
      state={state}
      activeTab={officerTab}
      onTabChange={setOfficerTab}
      onSelectStation={handleSelectStation}
      onVerifyReturn={handleVerifyReturn}
      onRotateQrManual={handleRotateQrManual}
    />
  );

  const handleAdminLoginSubmit = (ev: React.FormEvent) => {
    ev.preventDefault();
    const normalized = adminEmailInput.trim().toLowerCase();
    if (normalized !== 'admin.sarpras@umy.ac.id') {
      setAdminLoginError('Gunakan akun Admin resmi: admin.sarpras@umy.ac.id');
      return;
    }
    setAdminLoginError('');
    setAdminAccount({ name: 'Admin Sarpras UMY', email: normalized });
    showToast('Masuk ke Panel Admin Web sebagai Admin Sarpras UMY');
  };

  const adminNode = adminAccount ? (
    <div>
      <div
        className="card"
        style={{
          marginBottom: 14,
          padding: '10px 16px',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: 12,
          flexWrap: 'wrap',
        }}
      >
        <div className="flex-gap">
          <span className="badge badge-positive">
            <ShieldCheck className="icon" aria-hidden="true" />
            <span>Admin Aktif</span>
          </span>
          <span style={{ fontWeight: 600, fontSize: 13.5 }}>{adminAccount.name}</span>
          <span className="mono muted" style={{ fontSize: 12 }}>
            ({adminAccount.email})
          </span>
        </div>
        <button
          type="button"
          className="btn btn-secondary btn-sm"
          onClick={() => {
            setAdminAccount(null);
            showToast('Keluar dari akun Admin Web');
          }}
        >
          <LogOut className="icon" aria-hidden="true" />
          <span>Keluar Admin</span>
        </button>
      </div>
      <AdminDashboard
        state={state}
        activeTab={adminTab}
        onTabChange={setAdminTab}
        onResolveTicket={handleResolveTicket}
        onRestoreStudent={handleRestoreStudent}
        onGrantOfficerAccess={handleGrantOfficerAccess}
        onGrantOfficerByEmail={handleGrantOfficerByEmail}
        onRevokeOfficerAccess={handleRevokeOfficerAccess}
        onUpdateOfficerStation={handleUpdateOfficerStation}
      />
    </div>
  ) : (
    <div className="card" style={{ maxWidth: 460, margin: '24px auto' }}>
      <div className="card-header">
        <div>
          <h3 className="card-title">Masuk Panel Admin Web</h3>
          <p className="card-desc">
            Role Admin memerlukan akun admin untuk mem-promote penjaga pos, memulihkan akun, dan
            mengelola tiket mekanik
          </p>
        </div>
        <ShieldCheck className="icon" aria-hidden="true" style={{ color: 'var(--accent)' }} />
      </div>
      <form onSubmit={handleAdminLoginSubmit} noValidate>
        <div className="field-group">
          <label className="field-label" htmlFor="adminWebEmail">
            Email Akun Admin
          </label>
          <input
            id="adminWebEmail"
            className="input mono"
            type="email"
            placeholder="admin.sarpras@umy.ac.id"
            value={adminEmailInput}
            onChange={(ev) => setAdminEmailInput(ev.target.value)}
          />
        </div>
        {adminLoginError ? (
          <div className="alert-banner alert-negative" style={{ marginBottom: 12 }}>
            {adminLoginError}
          </div>
        ) : null}
        <button type="submit" className="btn btn-primary btn-block">
          Masuk dengan Akun Admin
        </button>
      </form>
      <div className="card-divider">
        <button
          type="button"
          className="account-option"
          style={{ width: '100%', borderColor: 'var(--border-hairline)', background: 'var(--bg-subtle)' }}
          onClick={() => {
            setAdminLoginError('');
            setAdminAccount({ name: 'Admin Sarpras UMY', email: 'admin.sarpras@umy.ac.id' });
            showToast('Masuk ke Panel Admin Web sebagai Admin Sarpras UMY');
          }}
        >
          <div className="account-option-info">
            <div className="account-option-name">Admin Sarpras UMY</div>
            <div className="account-option-meta mono">admin.sarpras@umy.ac.id</div>
          </div>
          <span className="badge badge-accent">Akun Admin</span>
        </button>
      </div>
    </div>
  );

  const unifiedMobileNode = (
    <UnifiedMobileApp
      state={state}
      studentTab={studentTab}
      officerTab={officerTab}
      onStudentTabChange={handleStudentTabChange}
      onOfficerTabChange={setOfficerTab}
      onLoginEmail={handleLoginEmail}
      onLoginPreset={handleLoginPreset}
      onLogout={handleLogout}
      onSwitchStudent={handleSwitchStudent}
      onScanToken={handleScanToken}
      onCancelScanState={handleCancelScanState}
      onBorrowBike={handleBorrowBike}
      onSubmitPhotoReturn={handleSubmitPhotoReturn}
      onReportDamage={handleReportDamage}
      onSelectStation={handleSelectStation}
      onVerifyReturn={handleVerifyReturn}
      onRotateQrManual={handleRotateQrManual}
      onRequestOfficerAccess={handleRequestOfficerAccess}
      onOpenWebAdmin={handleOpenWebAdmin}
      onNotify={showToast}
      fullScreen={isStandaloneMobile}
    />
  );

  if (isStandaloneMobile) {
    return (
      <>
        <main className="standalone-mobile-root">{unifiedMobileNode}</main>
        {toast && (
          <div className="toast" role="status" aria-live="polite">
            {toast}
          </div>
        )}
      </>
    );
  }

  return (
    <>
      <header className="topbar">
        <div className="topbar-inner">
          <div className="brand">
            <img src="./assets/icon.svg" alt="Logo TapRide UMY" className="brand-logo" />
            <div>
              <h1 className="brand-title">TapRide UMY</h1>
              <p className="brand-sub">Peminjaman Sepeda Kampus</p>
            </div>
          </div>

          <nav className="nav-tabs" aria-label="Tampilan perangkat">
            {(
              [
                ['split', 'Demo Sinkron'],
                ['mobile', 'Aplikasi HP'],
                ['student', 'Mahasiswa'],
                ['officer', 'Petugas Pos'],
                ['admin', 'Admin Web'],
              ] as const
            ).map(([id, label]) => (
              <button
                key={id}
                type="button"
                className={`nav-tab ${view === id ? 'active' : ''}`}
                onClick={() => setView(id)}
              >
                {label}
              </button>
            ))}
          </nav>

          <div className="topbar-actions">
            <select
              id="phaseSelect"
              className="phase-select"
              aria-label="Pilih tahap implementasi"
              value={state.phase}
              onChange={(e) => handlePhaseChange(e.target.value as ImplementationPhase)}
            >
              <option value="pilot">Tahap 1 · Uji Coba 2 Pos (Software)</option>
              <option value="iot">Tahap 2 · Smart-Lock IoT + QR</option>
            </select>
          </div>
        </div>
      </header>

      <main className="workspace">
        <section className="context-strip">
          <div className="context-text">
            <span
              className={`status-dot ${syncMode !== 'local' ? 'sync-lan' : ''}`}
              aria-hidden="true"
            />
            <span>
              {state.phase === 'pilot' ? (
                <>
                  <strong>Tahap 1:</strong> Uji coba software di 2 pos (Gedung F &amp;
                  Perpustakaan). Ekspansi seluruh pos dibahas setelah evaluasi KPI.
                </>
              ) : (
                <>
                  <strong>Tahap 2:</strong> Smart-Lock KTM (RFID &amp; solenoid 12V) aktif bersama
                  Scan QR Code di seluruh 9 pos kampus.
                </>
              )}
            </span>
          </div>

          <div className="flex-gap">
            <span
              className={`badge ${syncMode !== 'local' ? 'badge-positive' : 'badge-neutral'}`}
            >
              <span className="dot" />
              {syncBadgeLabel}
            </span>
            <button type="button" className="btn btn-secondary btn-sm" onClick={handleReset}>
              <RotateCcw className="icon" aria-hidden="true" />
              Reset Simulasi
            </button>
          </div>
        </section>

        <section className="demo-stepper" aria-label="Alur demo interaktif">
          <button
            type="button"
            className="demo-stepper-header"
            aria-expanded={stepperOpen}
            onClick={() => setStepperOpen((o) => !o)}
          >
            <span className="demo-stepper-title">
              Alur Demo Interaktif
              <span className="badge badge-accent tabular">
                {completedCount}/5 selesai
              </span>
            </span>
            <ChevronDown
              size={16}
              style={{
                transform: stepperOpen ? 'rotate(180deg)' : 'rotate(0deg)',
                transition: 'transform 160ms var(--ease)',
                color: 'var(--ink-muted)',
              }}
              aria-hidden="true"
            />
          </button>

          {stepperOpen && (
            <div className="demo-stepper-grid">
              {demoSteps.map((step, idx) => (
                <div key={step.label} className={`demo-step-pill ${step.done ? 'done' : ''}`}>
                  <span className="demo-step-num">
                    {step.done ? <Check size={12} aria-hidden="true" /> : idx + 1}
                  </span>
                  <span>{step.label}</span>
                </div>
              ))}
            </div>
          )}
        </section>

        {view === 'split' && (
          <section className="split-layout">
            <div className="phone-wrap">{studentNode}</div>
            <div>{officerNode}</div>
          </section>
        )}
        {view === 'mobile' && <section className="mobile-view-wrap">{unifiedMobileNode}</section>}
        {view === 'student' && (
          <section className="phone-wrap">{studentNode}</section>
        )}
        {view === 'officer' && <section>{officerNode}</section>}
        {view === 'admin' && <section>{adminNode}</section>}
      </main>

      {toast && (
        <div className="toast" role="status" aria-live="polite">
          {toast}
        </div>
      )}
    </>
  );
}
