import { useEffect, useState } from 'react';
import {
  ChevronDown,
  Eye,
  EyeOff,
  Globe,
  Lock,
  LogOut,
  ShieldAlert,
  ShieldCheck,
  User,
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
  onOpenWebAdmin: _onOpenWebAdmin,
  onNotify,
  fullScreen = false,
}: UnifiedMobileAppProps) {
  const [session, setSession] = useState<MobileSession>({ kind: 'none' });
  const [lang, setLang] = useState<'id' | 'en'>('id');
  const [accountDropdownOpen, setAccountDropdownOpen] = useState(false);
  const [emailInput, setEmailInput] = useState('');
  const [passwordInput, setPasswordInput] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [nameInput, setNameInput] = useState('');
  const [nimInput, setNimInput] = useState('');
  const [loginError, setLoginError] = useState('');
  const [loginHint, setLoginHint] = useState('');
  const [requestOpen, setRequestOpen] = useState(false);
  const [requestStationId, setRequestStationId] = useState('pos-f');
  const [deviceId] = useState<string>(() => getOrCreateDeviceId());
  const [deviceName] = useState<string>(() => {
    const ua = navigator.userAgent;
    if (/Android/i.test(ua)) return 'Perangkat Android (Chrome/PWA)';
    if (/iPhone|iPad/i.test(ua)) return 'Perangkat iOS (Safari/PWA)';
    return 'Perangkat Web / PWA';
  });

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
    const isEn = lang === 'en';
    const officerAccounts = getOfficerAccessList(state);
    const selectableAccounts = [
      ...state.students.map((s) => ({
        id: s.id,
        name: s.name,
        email: s.email,
        nim: s.nim,
        roleLabel: isEn ? 'Student' : 'Mahasiswa',
      })),
      ...officerAccounts.map((o) => ({
        id: o.id,
        name: o.name,
        email: o.email,
        nim: '',
        roleLabel:
          o.status === 'active'
            ? `${isEn ? 'Officer' : 'Penjaga'} ${o.stationId ? getStation(state, o.stationId).code : ''}`
            : o.status === 'pending'
              ? 'Pending Grant'
              : isEn
                ? 'Officer'
                : 'Penjaga',
      })),
    ];

    const handlePickAccount = (acc: (typeof selectableAccounts)[number]) => {
      setEmailInput(acc.email);
      setPasswordInput('123456');
      setNameInput(acc.name);
      setNimInput(acc.nim || '123456');
      setLoginError('');
      setAccountDropdownOpen(false);
    };

    return (
      <div className="login-umy-stage">
        <div className="login-umy-arch-bg" aria-hidden="true" />
        <div className="login-umy-card">
          <div className="login-umy-top">
            <div className="login-umy-brand">
              <img src="./assets/icon.svg" alt="Logo TapRide UMY" className="login-umy-logo" />
              <div>
                <div className="login-umy-title">TapRide UMY</div>
                <div className="login-umy-subtitle">
                  {isEn ? 'Campus Bike Sharing System' : 'Sistem Sepeda Kampus'}
                </div>
              </div>
            </div>
            <button
              type="button"
              className="login-umy-lang"
              style={{ cursor: 'pointer' }}
              aria-label={isEn ? 'Switch language to Indonesian' : 'Ganti bahasa ke Inggris'}
              onClick={() => {
                setLang((prev) => (prev === 'id' ? 'en' : 'id'));
                setLoginHint('');
              }}
            >
              <Globe size={14} aria-hidden="true" />
              <span>{isEn ? 'EN' : 'ID'}</span>
            </button>
          </div>

          <p className="login-umy-lead">
            {isEn ? (
              <>
                *Use your UMY campus account (<code>@mail.umy.ac.id</code> for students or{' '}
                <code>@umy.ac.id</code> for station officers)
              </>
            ) : (
              <>
                *Gunakan akun kampus UMY (<code>@mail.umy.ac.id</code> untuk mahasiswa atau{' '}
                <code>@umy.ac.id</code> untuk petugas pos)
              </>
            )}
          </p>

          <form onSubmit={handleUnifiedLogin} noValidate className="login-umy-form">
            <div
              className="login-umy-picker-wrap"
              onMouseEnter={() => setAccountDropdownOpen(true)}
              onMouseLeave={() => setAccountDropdownOpen(false)}
            >
              <div className="login-umy-pill">
                <span className="login-umy-pill-icon">
                  <User size={18} aria-hidden="true" />
                </span>
                <span className="login-umy-pill-divider" aria-hidden="true" />
                <input
                  id="unifiedEmail"
                  className="login-umy-input"
                  type="email"
                  placeholder={isEn ? 'UMY Campus Email' : 'Email Kampus UMY'}
                  value={emailInput}
                  onFocus={() => setAccountDropdownOpen(true)}
                  onChange={(ev) => setEmailInput(ev.target.value)}
                />
                <button
                  type="button"
                  className="login-umy-eye"
                  aria-label={isEn ? 'Show account list' : 'Tampilkan daftar akun'}
                  onClick={() => setAccountDropdownOpen((prev) => !prev)}
                >
                  <ChevronDown size={17} />
                </button>
              </div>

              {accountDropdownOpen ? (
                <div className="login-umy-dropdown" role="listbox" aria-label="Daftar akun">
                  {selectableAccounts.map((acc) => (
                    <button
                      key={acc.id}
                      type="button"
                      className="login-umy-dropdown-item"
                      onClick={() => handlePickAccount(acc)}
                    >
                      <div className="login-umy-dropdown-info">
                        <span className="login-umy-dropdown-name">{acc.name}</span>
                        <span className="login-umy-dropdown-email">{acc.email}</span>
                      </div>
                      <span className="login-umy-dropdown-role">{acc.roleLabel}</span>
                    </button>
                  ))}
                </div>
              ) : null}
            </div>

            <div className="login-umy-pill">
              <span className="login-umy-pill-icon">
                <Lock size={18} aria-hidden="true" />
              </span>
              <span className="login-umy-pill-divider" aria-hidden="true" />
              <input
                id="unifiedPassword"
                className="login-umy-input"
                type={showPassword ? 'text' : 'password'}
                placeholder={isEn ? 'Password / Student ID (NIM)' : 'Password / NIM'}
                value={passwordInput}
                onChange={(ev) => {
                  setPasswordInput(ev.target.value);
                  if (!nimInput) setNimInput(ev.target.value);
                }}
              />
              <button
                type="button"
                className="login-umy-eye"
                aria-label={
                  showPassword
                    ? isEn
                      ? 'Hide password'
                      : 'Sembunyikan password'
                    : isEn
                      ? 'Show password'
                      : 'Tampilkan password'
                }
                onClick={() => setShowPassword((prev) => !prev)}
              >
                {showPassword ? <EyeOff size={17} /> : <Eye size={17} />}
              </button>
            </div>

            {emailInput.toLowerCase().endsWith('@mail.umy.ac.id') ? (
              <div className="mobile-two-col">
                <div className="login-umy-pill compact">
                  <input
                    id="unifiedName"
                    className="login-umy-input"
                    type="text"
                    placeholder={isEn ? 'Full Name' : 'Nama Lengkap'}
                    value={nameInput}
                    onChange={(ev) => setNameInput(ev.target.value)}
                  />
                </div>
                <div className="login-umy-pill compact">
                  <input
                    id="unifiedNim"
                    className="login-umy-input"
                    type="text"
                    placeholder={isEn ? 'Student ID (NIM)' : 'NIM Mahasiswa'}
                    value={nimInput}
                    onChange={(ev) => setNimInput(ev.target.value)}
                  />
                </div>
              </div>
            ) : null}

            {loginError ? <div className="login-umy-error">{loginError}</div> : null}
            {loginHint ? <div className="login-umy-hint">{loginHint}</div> : null}

            <button type="submit" className="login-umy-submit">
              Login
            </button>
          </form>

          <div className="login-umy-links">
            <button
              type="button"
              className="login-umy-link"
              onClick={() =>
                setLoginHint(
                  isEn
                    ? 'Reset your UMY account password via the MyUMY SSO / BTI UMY service.'
                    : 'Reset password akun UMY melalui layanan SSO MyUMY / BTI UMY.',
                )
              }
            >
              {isEn ? 'Forgot Password' : 'Lupa Password'}
            </button>
            <button
              type="button"
              className="login-umy-link"
              onClick={() =>
                setLoginHint(
                  isEn
                    ? 'New station officers can log in with @umy.ac.id and be activated by Admin.'
                    : 'Petugas pos baru dapat login memakai @umy.ac.id lalu diaktifkan oleh Admin.',
                )
              }
            >
              {isEn ? 'Station officer access info' : 'Info akses petugas pos'}
            </button>
          </div>

          <p className="login-umy-copyright">
            Copyright © 2026 TapRide. All rights reserved
          </p>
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
              Akses Admin Terbatas
            </h2>
            <p className="muted" style={{ textAlign: 'center', margin: 0 }}>
              Silakan buka portal khusus Admin untuk mengelola perangkat petugas pos.
            </p>
          </div>
          <button
            type="button"
            className="btn btn-secondary btn-block"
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
              <p className="muted" style={{ margin: '0 0 12px', fontSize: 12.5 }}>
                Status: Menunggu Admin menyetujui perangkat ini di Panel Admin Web.
              </p>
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
