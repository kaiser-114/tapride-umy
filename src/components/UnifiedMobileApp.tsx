import { useEffect, useState } from 'react';
import {
  ExternalLink,
  LogOut,
  RefreshCw,
  ShieldAlert,
  ShieldCheck,
  Smartphone,
  UserCheck,
} from 'lucide-react';
import type {
  ActionResult,
  DirectOfficerGrantInput,
  LoginEmailInput,
  OfficerAccessEntry,
  OfficerRequestInput,
  OfficerTab,
  StudentTab,
  TapRideState,
} from '../types/tapride';
import {
  findOfficerAccessByEmail,
  getOfficerAccessList,
  getStation,
  isValidStaffUmyEmail,
} from '../core/engine';
import { StudentApp } from './StudentApp';
import { OfficerConsole } from './OfficerConsole';

type MobileSession =
  | { kind: 'none' }
  | { kind: 'student'; studentId: string }
  | { kind: 'officer'; email: string }
  | { kind: 'admin'; email: string; name: string };

interface UnifiedMobileAppProps {
  state: TapRideState;
  studentTab: StudentTab;
  officerTab: OfficerTab;
  onStudentTabChange: (tab: StudentTab) => void;
  onOfficerTabChange: (tab: OfficerTab) => void;
  onLoginEmail: (input: LoginEmailInput) => ActionResult;
  onLoginPreset: (studentId: string) => ActionResult;
  onLogout: () => void;
  onSwitchStudent: (studentId: string) => void;
  onScanToken: (rawToken: string, method?: 'qr' | 'rfid', targetStationId?: string) => ActionResult;
  onCancelScanState: () => void;
  onBorrowBike: (bikeId: string, safetyChecked: boolean) => ActionResult;
  onSubmitPhotoReturn: (stationId: string, photoDataUrl: string | null) => ActionResult;
  onReportDamage: (historyId: string, issue?: string) => ActionResult;
  onSelectStation: (stationId: string) => void;
  onVerifyReturn: (loanId: string, isValid: boolean) => ActionResult;
  onRotateQrManual: (stationId: string) => void;
  onRequestOfficerAccess: (input: OfficerRequestInput) => ActionResult;
  onGrantOfficerAccess?: (entryId: string, stationId: string) => ActionResult;
  onGrantOfficerByEmail?: (input: DirectOfficerGrantInput) => ActionResult;
  onOpenWebAdmin: () => void;
  onNotify: (msg: string) => void;
  fullScreen?: boolean;
}

const ADMIN_EMAIL = 'admin.sarpras@umy.ac.id';
const DEVICE_KEY = 'tapride_umy_device_id_v1';

function getOrCreateDeviceId(): string {
  try {
    const existing = window.localStorage.getItem(DEVICE_KEY);
    if (existing) return existing;
    const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
    let suffix = '';
    for (let i = 0; i < 4; i += 1) {
      suffix += chars[Math.floor(Math.random() * chars.length)];
    }
    const created = `AND-${suffix}`;
    window.localStorage.setItem(DEVICE_KEY, created);
    return created;
  } catch {
    return 'AND-DEMO';
  }
}

export function UnifiedMobileApp({
  state,
  studentTab,
  officerTab,
  onStudentTabChange,
  onOfficerTabChange,
  onLoginEmail,
  onLoginPreset,
  onLogout,
  onSwitchStudent,
  onScanToken,
  onCancelScanState,
  onBorrowBike,
  onSubmitPhotoReturn,
  onReportDamage,
  onSelectStation,
  onVerifyReturn,
  onRotateQrManual,
  onRequestOfficerAccess,
  onOpenWebAdmin,
  onNotify,
  fullScreen = false,
}: UnifiedMobileAppProps) {
  const [session, setSession] = useState<MobileSession>({ kind: 'none' });
  const [emailInput, setEmailInput] = useState('');
  const [nameInput, setNameInput] = useState('');
  const [nimInput, setNimInput] = useState('');
  const [loginError, setLoginError] = useState('');
  const [requestOpen, setRequestOpen] = useState(false);
  const [requestStationId, setRequestStationId] = useState('pos-f');
  const [deviceId] = useState<string>(() => getOrCreateDeviceId());
  const [deviceName] = useState<string>(() => {
    const ua = navigator.userAgent;
    if (/Android/i.test(ua)) return 'Perangkat Android (Chrome/PWA)';
    if (/iPhone|iPad/i.test(ua)) return 'Perangkat iOS (Safari/PWA)';
    return 'Browser Demo TapRide';
  });

  const officerList = getOfficerAccessList(state);
  const activeOfficerEntry: OfficerAccessEntry | undefined =
    session.kind === 'officer' ? findOfficerAccessByEmail(state, session.email) : undefined;

  // Keep selected officer station aligned with granted station
  useEffect(() => {
    if (
      session.kind === 'officer' &&
      activeOfficerEntry?.status === 'active' &&
      activeOfficerEntry.stationId &&
      state.activeStationId !== activeOfficerEntry.stationId
    ) {
      onSelectStation(activeOfficerEntry.stationId);
    }
  }, [session, activeOfficerEntry, state.activeStationId, onSelectStation]);

  const handleUnifiedLogin = (ev: React.FormEvent) => {
    ev.preventDefault();
    const email = emailInput.trim().toLowerCase();
    if (!isValidStaffUmyEmail(email)) {
      setLoginError('Gunakan email resmi @mail.umy.ac.id atau @umy.ac.id.');
      return;
    }

    if (email === ADMIN_EMAIL) {
      setLoginError('');
      setSession({ kind: 'admin', email, name: 'Admin Sarpras UMY' });
      onNotify('Akun Admin dikenali. Kontrol penuh tersedia di Web Admin.');
      return;
    }

    const officerMatch = findOfficerAccessByEmail(state, email);
    if (officerMatch || email.endsWith('@umy.ac.id')) {
      setLoginError('');
      setSession({ kind: 'officer', email });
      if (officerMatch?.status === 'active') {
        onNotify(`Masuk sebagai Petugas Pos: ${officerMatch.name}`);
      } else {
        onNotify('Akun petugas terdeteksi. Menunggu grant akses dari Admin Web.');
      }
      return;
    }

    const res = onLoginEmail({
      name: nameInput.trim() || email.split('@')[0],
      nim: nimInput.trim() || '20250140999',
      email,
    });
    if (!res.ok) {
      setLoginError(res.message);
      return;
    }
    setLoginError('');
    setSession({ kind: 'student', studentId: res.state.activeStudentId });
  };

  const handleQuickLogout = () => {
    setSession({ kind: 'none' });
    setRequestOpen(false);
    setLoginError('');
    onLogout();
  };

  const currentStudent =
    session.kind === 'student'
      ? state.students.find((s) => s.id === session.studentId) ?? state.students[0]
      : state.students[0];

  const shellClass = fullScreen ? 'mobile-app-shell fullscreen' : 'mobile-app-shell';

  if (session.kind === 'none') {
    return (
      <div className={shellClass}>
        <div className="mobile-app-card">
          <div className="mobile-login-hero">
            <img src="./assets/icon.svg" alt="Logo TapRide UMY" className="mobile-logo-img" />
            <div>
              <h2 className="brand-title" style={{ fontSize: 19 }}>
                TapRide UMY
              </h2>
              <p className="brand-sub" style={{ fontSize: 12.5 }}>
                Satu aplikasi untuk Mahasiswa &amp; Perangkat Pos Penjaga
              </p>
            </div>
            <span className="badge badge-neutral mono" style={{ marginTop: 4 }}>
              <Smartphone size={12} aria-hidden="true" />
              {deviceId}
            </span>
          </div>

          <form onSubmit={handleUnifiedLogin} noValidate className="mobile-login-form">
            <div className="field-group">
              <label className="field-label" htmlFor="unifiedEmail">
                Email Kampus UMY
              </label>
              <input
                id="unifiedEmail"
                className="input mono"
                type="email"
                placeholder="nama@mail.umy.ac.id / petugas@umy.ac.id"
                value={emailInput}
                onChange={(ev) => setEmailInput(ev.target.value)}
              />
            </div>

            {emailInput.toLowerCase().endsWith('@mail.umy.ac.id') ? (
              <div className="mobile-two-col">
                <div className="field-group">
                  <label className="field-label" htmlFor="unifiedName">
                    Nama
                  </label>
                  <input
                    id="unifiedName"
                    className="input"
                    type="text"
                    placeholder="Nama lengkap"
                    value={nameInput}
                    onChange={(ev) => setNameInput(ev.target.value)}
                  />
                </div>
                <div className="field-group">
                  <label className="field-label" htmlFor="unifiedNim">
                    NIM
                  </label>
                  <input
                    id="unifiedNim"
                    className="input mono"
                    type="text"
                    placeholder="2025014..."
                    value={nimInput}
                    onChange={(ev) => setNimInput(ev.target.value)}
                  />
                </div>
              </div>
            ) : null}

            {loginError ? (
              <div className="alert-banner alert-negative" style={{ marginBottom: 10 }}>
                {loginError}
              </div>
            ) : null}

            <button type="submit" className="btn btn-primary btn-block">
              Masuk Aplikasi TapRide
            </button>
          </form>

          <div className="card-divider">
            <div className="account-popover-title" style={{ marginLeft: 0 }}>
              Akun Demo Cepat (Peran ditentukan oleh akun)
            </div>

            <div className="list-stack" style={{ gap: 8 }}>
              <button
                type="button"
                className="account-option"
                style={{ borderColor: 'var(--border-hairline)', background: 'var(--bg-subtle)' }}
                onClick={() => {
                  const res = onLoginPreset('m1');
                  if (res.ok) setSession({ kind: 'student', studentId: 'm1' });
                }}
              >
                <div className="account-option-info">
                  <div className="account-option-name">Bagas Setiawan</div>
                  <div className="account-option-meta mono">bagas.setiawan.ft20@mail.umy.ac.id</div>
                </div>
                <span className="badge badge-neutral">Mahasiswa</span>
              </button>

              {officerList.slice(0, 3).map((entry) => (
                <button
                  key={entry.id}
                  type="button"
                  className="account-option"
                  style={{ borderColor: 'var(--border-hairline)', background: 'var(--bg-subtle)' }}
                  onClick={() => {
                    setSession({ kind: 'officer', email: entry.email });
                    onNotify(
                      entry.status === 'active'
                        ? `Masuk sebagai Petugas Pos: ${entry.name}`
                        : `Status ${entry.name}: menunggu grant Admin Web`,
                    );
                  }}
                >
                  <div className="account-option-info">
                    <div className="account-option-name">{entry.name}</div>
                    <div className="account-option-meta mono">{entry.email}</div>
                  </div>
                  <span
                    className={`badge ${
                      entry.status === 'active'
                        ? 'badge-positive'
                        : entry.status === 'pending'
                          ? 'badge-warning'
                          : 'badge-negative'
                    }`}
                  >
                    {entry.status === 'active'
                      ? `Pos ${entry.stationId ? getStation(state, entry.stationId).code : ''}`
                      : entry.status === 'pending'
                        ? 'Pending Grant'
                        : 'Dicabut'}
                  </span>
                </button>
              ))}

              <button
                type="button"
                className="account-option"
                style={{ borderColor: 'var(--border-hairline)', background: 'var(--bg-subtle)' }}
                onClick={() => {
                  setSession({ kind: 'admin', email: ADMIN_EMAIL, name: 'Admin Sarpras UMY' });
                }}
              >
                <div className="account-option-info">
                  <div className="account-option-name">Admin Sarpras UMY</div>
                  <div className="account-option-meta mono">{ADMIN_EMAIL}</div>
                </div>
                <span className="badge badge-accent">Web Admin</span>
              </button>
            </div>
          </div>
        </div>
      </div>
    );
  }

  if (session.kind === 'admin') {
    return (
      <div className={shellClass}>
        <div className="mobile-app-card">
          <div className="mobile-login-hero">
            <img src="./assets/icon.svg" alt="Logo TapRide UMY" className="mobile-logo-img" />
            <h2 className="brand-title" style={{ fontSize: 18 }}>
              Akses Admin Web
            </h2>
            <p className="muted" style={{ textAlign: 'center', margin: 0 }}>
              Pemberian izin perangkat pos penjaga (<strong>Grant / Cabut Akses</strong>), analitik,
              dan tiket mekanik dikelola melalui panel <strong>Web Admin Vercel</strong>.
            </p>
          </div>

          <button type="button" className="btn btn-primary btn-block" onClick={onOpenWebAdmin}>
            <ExternalLink className="icon" aria-hidden="true" />
            <span>Buka Panel Kontrol Admin Web</span>
          </button>

          <button
            type="button"
            className="btn btn-secondary btn-block"
            style={{ marginTop: 10 }}
            onClick={handleQuickLogout}
          >
            <LogOut className="icon" aria-hidden="true" />
            <span>Keluar Akun</span>
          </button>
        </div>
      </div>
    );
  }

  if (session.kind === 'officer') {
    const isGranted = activeOfficerEntry?.status === 'active' && activeOfficerEntry.stationId;
    if (!isGranted) {
      const status = activeOfficerEntry?.status ?? 'none';
      const reqStation = activeOfficerEntry?.stationId
        ? getStation(state, activeOfficerEntry.stationId)
        : state.stations[0];

      return (
        <div className={shellClass}>
          <div className="mobile-app-card">
            <div className="mobile-status-header">
              <div className="flex-gap">
                <img src="./assets/icon.svg" alt="Logo TapRide UMY" className="brand-logo-sm" />
                <div>
                  <div className="brand-title" style={{ fontSize: 15 }}>
                    TapRide UMY
                  </div>
                  <div className="brand-sub mono">{session.email}</div>
                </div>
              </div>
              <button
                type="button"
                className="header-logout-btn"
                title="Keluar akun"
                aria-label="Keluar akun"
                onClick={handleQuickLogout}
              >
                <LogOut size={15} aria-hidden="true" />
              </button>
            </div>

            <div
              className={`alert-banner ${
                status === 'pending' ? 'alert-warning' : 'alert-negative'
              }`}
              style={{ marginBottom: 14 }}
            >
              <div className="flex-gap" style={{ marginBottom: 6 }}>
                <ShieldAlert size={18} aria-hidden="true" />
                <strong>
                  {status === 'pending'
                    ? 'Menunggu Persetujuan Admin Web'
                    : status === 'revoked'
                      ? 'Akses Perangkat Pos Dicabut'
                      : 'Perangkat Belum Diotorisasi'}
                </strong>
              </div>
              <p style={{ margin: 0, fontSize: 12.5 }}>
                {status === 'pending'
                  ? `Pengajuan perangkat untuk ${reqStation.name} sudah masuk antrean. QR Pos otomatis terbuka begitu Admin menekan Grant Akses Pos.`
                  : status === 'revoked'
                    ? activeOfficerEntry?.note ??
                      'Admin telah mencabut izin perangkat ini untuk menampilkan QR Pos.'
                    : 'Ajukan perangkat HP ini agar Admin Web dapat mengaktifkan mode Perangkat Pos Penjaga.'}
              </p>
            </div>

            <div className="list-row" style={{ marginBottom: 14 }}>
              <div>
                <div className="list-row-title mono">{activeOfficerEntry?.deviceId ?? deviceId}</div>
                <div className="list-row-sub">
                  {activeOfficerEntry?.deviceName ?? deviceName}
                </div>
              </div>
              <span
                className={`badge ${status === 'pending' ? 'badge-warning' : 'badge-negative'}`}
              >
                {status === 'pending' ? 'Pending' : status === 'revoked' ? 'Dicabut' : 'Terkunci'}
              </span>
            </div>

            {status !== 'pending' ? (
              <div className="card-divider" style={{ marginTop: 0, marginBottom: 12 }}>
                <div className="field-group">
                  <label className="field-label" htmlFor="reqOfficerStation">
                    Pos Penjaga yang Diminta
                  </label>
                  <select
                    id="reqOfficerStation"
                    className="select"
                    value={requestStationId}
                    onChange={(ev) => setRequestStationId(ev.target.value)}
                  >
                    {state.stations.map((s) => (
                      <option key={s.id} value={s.id}>
                        {s.name}
                      </option>
                    ))}
                  </select>
                </div>
                <button
                  type="button"
                  className="btn btn-primary btn-block"
                  onClick={() =>
                    onRequestOfficerAccess({
                      name: activeOfficerEntry?.name ?? session.email.split('@')[0],
                      email: session.email,
                      stationId: requestStationId,
                      deviceId: activeOfficerEntry?.deviceId ?? deviceId,
                      deviceName: activeOfficerEntry?.deviceName ?? deviceName,
                    })
                  }
                >
                  <ShieldCheck className="icon" aria-hidden="true" />
                  <span>Ajukan Akses Perangkat Pos</span>
                </button>
              </div>
            ) : (
              <button
                type="button"
                className="btn btn-secondary btn-block"
                style={{ marginBottom: 10 }}
                onClick={onOpenWebAdmin}
              >
                <RefreshCw className="icon" aria-hidden="true" />
                <span>Simulasi Demo: Buka Panel Admin Web</span>
              </button>
            )}

            <button type="button" className="btn btn-secondary btn-block" onClick={handleQuickLogout}>
              <LogOut className="icon" aria-hidden="true" />
              <span>Ganti Akun</span>
            </button>
          </div>
        </div>
      );
    }

    return (
      <div className={shellClass} style={{ maxWidth: fullScreen ? '100%' : 560 }}>
        <div className="mobile-officer-banner">
          <div className="flex-gap">
            <img src="./assets/icon.svg" alt="Logo TapRide UMY" className="brand-logo-sm" />
            <div>
              <div style={{ fontWeight: 700, fontSize: 14, color: 'var(--brand-deep)' }}>
                Mode Perangkat Pos · {activeOfficerEntry.name}
              </div>
              <div className="muted mono" style={{ fontSize: 11.5 }}>
                {activeOfficerEntry.deviceId} · Grant aktif dari Admin Web
              </div>
            </div>
          </div>
          <button type="button" className="btn btn-secondary btn-sm" onClick={handleQuickLogout}>
            <LogOut className="icon" aria-hidden="true" />
            <span>Keluar</span>
          </button>
        </div>

        <OfficerConsole
          state={state}
          activeTab={officerTab}
          onTabChange={onOfficerTabChange}
          onSelectStation={onSelectStation}
          onVerifyReturn={onVerifyReturn}
          onRotateQrManual={onRotateQrManual}
          lockedStationId={activeOfficerEntry.stationId}
          officerDevice={activeOfficerEntry}
        />
      </div>
    );
  }

  // Student session (with optional request-officer-device drawer below)
  return (
    <div className={shellClass}>
      <div className="phone-wrap">
        <StudentApp
          state={state}
          activeTab={studentTab}
          onTabChange={onStudentTabChange}
          onLoginEmail={onLoginEmail}
          onLoginPreset={onLoginPreset}
          onLogout={handleQuickLogout}
          onSwitchStudent={(sid) => {
            setSession({ kind: 'student', studentId: sid });
            onSwitchStudent(sid);
          }}
          onScanToken={onScanToken}
          onCancelScanState={onCancelScanState}
          onBorrowBike={onBorrowBike}
          onSubmitPhotoReturn={onSubmitPhotoReturn}
          onReportDamage={onReportDamage}
          onNotify={onNotify}
        />
      </div>

      <div className="mobile-officer-request-bar">
        {!requestOpen ? (
          <button
            type="button"
            className="btn btn-secondary btn-sm btn-block"
            onClick={() => setRequestOpen(true)}
          >
            <UserCheck className="icon" aria-hidden="true" />
            <span>Ajukan Perangkat Ini sebagai Pos Penjaga</span>
          </button>
        ) : (
          <div className="card" style={{ marginBottom: 0, padding: 14 }}>
            <div className="card-header" style={{ marginBottom: 8 }}>
              <div>
                <h3 className="card-title" style={{ fontSize: 13.5 }}>
                  Pengajuan Perangkat Pos ({deviceId})
                </h3>
                <p className="card-desc">
                  Memerlukan persetujuan Admin melalui Web Control Panel
                </p>
              </div>
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={() => setRequestOpen(false)}
              >
                Tutup
              </button>
            </div>
            <div className="flex-gap">
              <select
                className="select select-compact"
                style={{ flex: 1 }}
                aria-label="Pilih pos yang diajukan"
                value={requestStationId}
                onChange={(ev) => setRequestStationId(ev.target.value)}
              >
                {state.stations.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.name}
                  </option>
                ))}
              </select>
              <button
                type="button"
                className="btn btn-primary btn-sm"
                onClick={() => {
                  const res = onRequestOfficerAccess({
                    name: currentStudent.name,
                    email: currentStudent.email,
                    stationId: requestStationId,
                    deviceId,
                    deviceName,
                  });
                  if (res.ok) {
                    setRequestOpen(false);
                    setSession({ kind: 'officer', email: currentStudent.email });
                  }
                }}
              >
                Kirim Pengajuan
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
