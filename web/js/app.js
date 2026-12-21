'use strict';
/* =====================================================================
   SmartBank frontend - plain JavaScript, no libraries.
   Talks to the Java server through /api/...
   ===================================================================== */

// ---------------------------------------------------------------- helpers
const $ = (sel, root = document) => root.querySelector(sel);
const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const inr = n => new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' }).format(Number(n) || 0);
const inrShort = n => inr(n).replace(/\.00$/, '');

const store = {
  get(k) { try { return sessionStorage.getItem(k); } catch (e) { return null; } },
  set(k, v) { try { sessionStorage.setItem(k, v); } catch (e) { /* ignore */ } },
  del(k) { try { sessionStorage.removeItem(k); } catch (e) { /* ignore */ } },
};

const parseDate = s => (/^\d{4}-\d{2}-\d{2}$/.test(s) ? new Date(s + 'T00:00:00') : new Date(s));
const fmtDay = s => (s ? parseDate(s).toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' }) : '-');
const fmtDateTime = s => (s ? parseDate(s).toLocaleString('en-IN', { day: '2-digit', month: 'short', hour: 'numeric', minute: '2-digit' }) : '-');
const initials = name => String(name || '?').split(/\s+/).filter(Boolean).slice(0, 2).map(w => w[0].toUpperCase()).join('');
const firstName = name => String(name || '').split(/\s+/)[0];
const greeting = () => { const h = new Date().getHours(); return h < 12 ? 'Good morning' : h < 17 ? 'Good afternoon' : 'Good evening'; };
const isoLocal = d => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

const ICONS = {
  home: '<path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/><polyline points="9 22 9 12 15 12 15 22"/>',
  user: '<path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/>',
  users: '<path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/>',
  lock: '<rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/>',
  logout: '<path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" y1="12" x2="9" y2="12"/>',
  plus: '<line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/>',
  minus: '<line x1="5" y1="12" x2="19" y2="12"/>',
  send: '<line x1="22" y1="2" x2="11" y2="13"/><polygon points="22 2 15 22 11 13 2 9 22 2"/>',
  file: '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/>',
  eye: '<path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/>',
  eyeoff: '<path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19m-6.72-1.07a3 3 0 1 1-4.24-4.24"/><line x1="1" y1="1" x2="23" y2="23"/>',
  copy: '<rect x="9" y="9" width="13" height="13" rx="2" ry="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/>',
  shield: '<path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>',
  check: '<polyline points="20 6 9 17 4 12"/>',
  x: '<line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>',
  search: '<circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/>',
  arrowIn: '<line x1="17" y1="7" x2="7" y2="17"/><polyline points="17 17 7 17 7 7"/>',
  arrowOut: '<line x1="7" y1="17" x2="17" y2="7"/><polyline points="7 7 17 7 17 17"/>',
  card: '<rect x="1" y="4" width="22" height="16" rx="2" ry="2"/><line x1="1" y1="10" x2="23" y2="10"/>',
  activity: '<polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/>',
  download: '<path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/>',
  grid: '<rect x="3" y="3" width="7" height="7"/><rect x="14" y="3" width="7" height="7"/><rect x="14" y="14" width="7" height="7"/><rect x="3" y="14" width="7" height="7"/>',
  refresh: '<polyline points="23 4 23 10 17 10"/><polyline points="1 20 1 14 7 14"/><path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"/>',
  trend: '<polyline points="23 6 13.5 15.5 8.5 10.5 1 18"/><polyline points="17 6 23 6 23 12"/>',
};
const ic = name => `<svg class="i" viewBox="0 0 24 24" aria-hidden="true">${ICONS[name] || ''}</svg>`;

// ---------------------------------------------------------------- state
const S = {
  token: store.get('sb_token'),
  role: store.get('sb_role'),
  me: null,
  recent: [],
  full: null,
  view: 'overview',
  hide: false,
  txFilter: 'all',
  authTab: 'login',
  registered: null,
  prefill: '',
  pending: null,
  adminView: 'dashboard',
  admin: { summary: null, customers: [], accounts: [], txns: [], search: null, txAcc: '' },
  _confirm: null,
};

function setSession(token, role) {
  S.token = token; S.role = role;
  store.set('sb_token', token); store.set('sb_role', role);
}
function clearSession() {
  S.token = null; S.role = null; S.me = null;
  store.del('sb_token'); store.del('sb_role');
}

// ---------------------------------------------------------------- api
async function api(path, { method = 'GET', body } = {}) {
  const headers = { 'Content-Type': 'application/json' };
  if (S.token) headers.Authorization = 'Bearer ' + S.token;
  let res;
  try {
    res = await fetch('/api' + path, { method, headers, body: body ? JSON.stringify(body) : undefined });
  } catch (e) {
    throw new Error('Cannot reach the SmartBank server. Is it still running?');
  }
  let data = null;
  try { data = await res.json(); } catch (e) { /* no body */ }
  if (!res.ok) {
    if (res.status === 401 && S.token) {
      clearSession(); closeModal(); renderAuth();
      toast('Your session has expired. Please sign in again.', 'error');
    }
    throw new Error((data && data.error) || 'Something went wrong. Please try again.');
  }
  return data;
}

// ---------------------------------------------------------------- toast & modal
function toast(msg, type = 'ok') {
  const el = document.createElement('div');
  el.className = 'toast ' + type;
  el.setAttribute('role', type === 'error' ? 'alert' : 'status');
  el.innerHTML = ic(type === 'error' ? 'x' : 'check') + '<span>' + esc(msg) + '</span>';
  $('#toasts').appendChild(el);
  setTimeout(() => el.remove(), type === 'error' ? 5000 : 3200);
}

function openModal(html) {
  $('#modal-root').innerHTML = `<div class="overlay" data-action="overlay"><div class="modal" role="dialog" aria-modal="true">${html}</div></div>`;
  const first = $('#modal-root input, #modal-root select, #modal-root textarea');
  if (first) setTimeout(() => first.focus(), 30);
}
function closeModal() {
  $('#modal-root').innerHTML = '';
  if (S._confirm) { const r = S._confirm; S._confirm = null; r(false); }
}
function modalHead(title, sub) {
  return `<div class="modal-head"><h3>${esc(title)}</h3><button class="close-x" data-action="closeModal" aria-label="Close">${ic('x')}</button></div>${sub ? `<p class="sub">${sub}</p>` : ''}`;
}
function confirmBox({ title, message, confirmText = 'Confirm', danger = false }) {
  return new Promise(resolve => {
    openModal(`${modalHead(title, esc(message))}
      <div class="modal-actions">
        <button class="btn btn-ghost" data-action="closeModal">Cancel</button>
        <button class="btn ${danger ? 'btn-danger' : 'btn-primary'}" data-action="confirmYes">${esc(confirmText)}</button>
      </div>`);
    S._confirm = resolve;
  });
}
function showReceipt(title, rows) {
  const m = $('.modal');
  if (!m) return;
  m.innerHTML = `<div class="success-box"><div class="big-check">${ic('check')}</div><h3 style="font-size:22px">${esc(title)}</h3>
    <div class="kv">${rows.map(([k, v]) => `<div class="row"><span>${esc(k)}</span><b>${esc(v)}</b></div>`).join('')}</div>
    <button class="btn btn-primary btn-block" data-action="closeModal">Done</button></div>`;
}
function setBusy(btn, on) { if (btn) btn.classList.toggle('busy', on); }
async function copyText(text) {
  try { await navigator.clipboard.writeText(text); toast('Copied ' + text); }
  catch (e) { toast('Copy not available in this browser', 'error'); }
}

// ================================================================= AUTH
function renderAuth() {
  const t = S.authTab;
  let inner;
  if (S.registered) inner = registeredView();
  else if (t === 'login') inner = loginForm();
  else if (t === 'register') inner = registerForm();
  else inner = adminForm();

  $('#app').innerHTML = `
  <div class="auth">
    <aside class="auth-brand">
      <div class="logo" style="position:relative;z-index:1"><span class="logo-mark">${ic('trend')}</span> SmartBank</div>
      <div class="brand-copy" style="position:relative;z-index:1">
        <h1>Banking that keeps up with you.</h1>
        <p>Open an account in a minute, move money instantly and keep an eye on every rupee from one simple dashboard.</p>
        <ul class="features">
          <li><span class="ic">${ic('send')}</span> Instant, safe fund transfers</li>
          <li><span class="ic">${ic('shield')}</span> PIN-protected accounts with encrypted credentials</li>
          <li><span class="ic">${ic('file')}</span> Live statements you can download</li>
        </ul>
      </div>
      <div class="brand-foot">&copy; SmartBank &middot; Built with Java, JDBC &amp; Oracle</div>
    </aside>
    <main class="auth-main"><div class="auth-card">
      ${S.registered ? '' : `<div class="tabs" role="tablist">
        <button class="tab ${t === 'login' ? 'active' : ''}" role="tab" data-action="authTab" data-tab="login">Sign in</button>
        <button class="tab ${t === 'register' ? 'active' : ''}" role="tab" data-action="authTab" data-tab="register">Open account</button>
        <button class="tab ${t === 'admin' ? 'active' : ''}" role="tab" data-action="authTab" data-tab="admin">Admin</button>
      </div>`}
      ${inner}
    </div></main>
  </div>`;
  const f = $('.auth-card input'); if (f && !S.registered) f.focus();
}

function loginForm() {
  return `<h2>Welcome back</h2><p class="sub">Sign in to your SmartBank account.</p>
  <form data-form="login" novalidate>
    <div class="form-error" role="alert"></div>
    <div class="field"><label for="acc">Account number</label>
      <input id="acc" name="account" class="input" placeholder="e.g. SB100001" value="${esc(S.prefill)}" autocomplete="off" style="text-transform:uppercase"></div>
    <div class="field"><label for="pin">4-digit PIN</label>
      <input id="pin" name="pin" class="input" type="password" inputmode="numeric" maxlength="4" data-digits placeholder="&bull;&bull;&bull;&bull;" autocomplete="off"></div>
    <button class="btn btn-primary btn-block" type="submit">Sign in</button>
  </form>
  <p class="small muted" style="margin-top:16px;text-align:center">New here? <button class="link" data-action="authTab" data-tab="register">Open an account</button></p>`;
}

function registerForm() {
  const maxDob = new Date(); maxDob.setFullYear(maxDob.getFullYear() - 18);
  return `<h2>Open your account</h2><p class="sub">It takes about a minute. You must be 18 or older.</p>
  <form data-form="register" novalidate>
    <div class="form-error" role="alert"></div>
    <div class="field"><label for="r-name">Full name</label><input id="r-name" name="name" class="input" autocomplete="name" placeholder="As on your Aadhaar"></div>
    <div class="grid-2">
      <div class="field"><label for="r-dob">Date of birth</label><input id="r-dob" name="dob" class="input" type="date" max="${isoLocal(maxDob)}"></div>
      <div class="field"><label for="r-mob">Mobile number</label><input id="r-mob" name="mobile" class="input" inputmode="numeric" maxlength="10" data-digits placeholder="10 digits" autocomplete="tel"></div>
    </div>
    <div class="field"><label for="r-email">Email</label><input id="r-email" name="email" class="input" type="email" autocomplete="email" placeholder="you@example.com"></div>
    <div class="field"><label for="r-addr">Address</label><textarea id="r-addr" name="address" class="input" rows="2" placeholder="House no, street, city"></textarea></div>
    <div class="grid-2">
      <div class="field"><label for="r-aad">Aadhaar number</label><input id="r-aad" name="aadhaar" class="input" inputmode="numeric" maxlength="12" data-digits placeholder="12 digits"></div>
      <div class="field"><label for="r-pan">PAN</label><input id="r-pan" name="pan" class="input" maxlength="10" data-upper placeholder="ABCDE1234F" style="text-transform:uppercase"></div>
    </div>
    <div class="grid-2">
      <div class="field"><label for="r-pin">Set 4-digit PIN</label><input id="r-pin" name="pin" class="input" type="password" inputmode="numeric" maxlength="4" data-digits placeholder="&bull;&bull;&bull;&bull;" autocomplete="new-password"></div>
      <div class="field"><label for="r-pin2">Confirm PIN</label><input id="r-pin2" name="confirmPin" class="input" type="password" inputmode="numeric" maxlength="4" data-digits placeholder="&bull;&bull;&bull;&bull;" autocomplete="new-password"></div>
    </div>
    <div class="field"><label for="r-dep">Initial deposit</label><input id="r-dep" name="deposit" class="input" inputmode="decimal" placeholder="Minimum &#8377;500" autocomplete="off"></div>
    <button class="btn btn-primary btn-block" type="submit">Create account</button>
  </form>`;
}

function adminForm() {
  return `<h2>Admin console</h2><p class="sub">Staff sign-in. Manage customers, accounts and transactions.</p>
  <form data-form="adminLogin" novalidate>
    <div class="form-error" role="alert"></div>
    <div class="field"><label for="a-user">Username</label><input id="a-user" name="username" class="input" autocomplete="username"></div>
    <div class="field"><label for="a-pass">Password</label><input id="a-pass" name="password" class="input" type="password" autocomplete="current-password"></div>
    <button class="btn btn-primary btn-block" type="submit">Sign in as admin</button>
  </form>`
  
}

function registeredView() {
  const r = S.registered;
  return `<div class="success-box"><div class="big-check">${ic('check')}</div>
    <h2>Account created!</h2><p class="muted">Welcome to SmartBank, ${esc(firstName(r.name))}. Keep your account number safe, you need it to sign in.</p>
    <div class="kv">
      <div class="row"><span>Account number</span><b>${esc(r.account)} <button class="link" data-action="copy" data-text="${esc(r.account)}" aria-label="Copy account number">${ic('copy')}</button></b></div>
      <div class="row"><span>Customer ID</span><b>${esc(r.customerId)}</b></div>
      <div class="row"><span>Opening balance</span><b>${inr(r.balance)}</b></div>
      <div class="row"><span>Transaction ID</span><b>${esc(r.txnId)}</b></div>
    </div>
    <button class="btn btn-primary btn-block" data-action="goLogin">Continue to sign in</button></div>`;
}

// ================================================================= CUSTOMER
const CUSTOMER_NAV = [
  ['overview', 'Overview', 'home'],
  ['transactions', 'Transactions', 'file'],
  ['profile', 'Profile', 'user'],
  ['security', 'Security', 'lock'],
];

function shell(navItems, active, navAction, titleHtml, userName, body, brandSuffix) {
  const nav = cls => navItems.map(([id, label, icon]) =>
    `<button class="nav-item ${id === active ? 'active' : ''}" data-action="${navAction}" data-view="${id}">${ic(icon)}<span>${label}</span></button>`).join('');
  return `<div class="shell">
    <aside class="sidebar">
      <div class="logo"><span class="logo-mark">${ic('trend')}</span> SmartBank${brandSuffix || ''}</div>
      ${nav()}
      <div class="spacer"></div>
      <button class="nav-item" data-action="logout">${ic('logout')}<span>Sign out</span></button>
    </aside>
    <div class="content">
      <header class="topbar">
        <div>${titleHtml}</div>
        <div class="user-chip"><span class="avatar">${esc(initials(userName))}</span><span class="nm">${esc(userName)}</span></div>
      </header>
      <main id="view">${body}</main>
    </div>
    <nav class="tabbar" aria-label="Main">${nav()}<button class="nav-item" data-action="logout">${ic('logout')}<span>Sign out</span></button></nav>
  </div>`;
}

async function loadCustomer() {
  const [me, recent] = await Promise.all([api('/me'), api('/statement?limit=10')]);
  S.me = me; S.recent = recent; S.view = 'overview';
  renderCustomer();
}

async function refreshCustomer() {
  try {
    const jobs = [api('/me'), api('/statement?limit=10')];
    if (S.view === 'transactions') jobs.push(api('/statement?limit=100'));
    const [me, recent, full] = await Promise.all(jobs);
    S.me = me; S.recent = recent; if (full) S.full = full;
    renderCustomer();
  } catch (e) { /* api() already handled expired sessions */ }
}

async function navCustomer(view) {
  S.view = view;
  if (view === 'transactions') {
    S.full = null;            // shows a loading skeleton until the data arrives
    renderCustomer();
    try { S.full = await api('/statement?limit=100'); } catch (e) { S.full = []; toast(e.message, 'error'); }
  }
  renderCustomer();
  window.scrollTo({ top: 0 });
}

function renderCustomer() {
  const m = S.me;
  const titles = {
    overview: `<h1>${greeting()}, ${esc(firstName(m.name))}</h1><p class="muted">Here is what is happening with your money.</p>`,
    transactions: '<h1>Transactions</h1><p class="muted">Your latest account activity.</p>',
    profile: '<h1>My profile</h1><p class="muted">Your details and account settings.</p>',
    security: '<h1>Security</h1><p class="muted">Keep your account safe.</p>',
  };
  const views = { overview: viewOverview, transactions: viewTransactions, profile: viewProfile, security: viewSecurity };
  $('#app').innerHTML = shell(CUSTOMER_NAV, S.view, 'nav', titles[S.view], m.name, views[S.view]());
}

function txnRow(t) {
  const cr = t.type === 'CREDIT', failed = t.status === 'FAILED';
  const amtCls = failed ? 'fail' : (cr ? 'cr' : 'dr');
  const icCls = failed ? 'ic-red' : (cr ? 'ic-green' : 'ic-blue');
  const icon = failed ? 'x' : (cr ? 'arrowIn' : 'arrowOut');
  return `<div class="txn">
    <div class="ic ${icCls}">${ic(icon)}</div>
    <div class="t"><b>${esc(t.description || t.category)}</b><small>${fmtDateTime(t.txnDate)} &middot; ${esc(t.id)}</small></div>
    <div class="amt ${amtCls}">${cr ? '+' : '&minus;'}${inr(t.amount)}<small>${failed ? '<span class="pill pill-failed">FAILED</span>' : 'Bal ' + inr(t.balanceAfter)}</small></div>
  </div>`;
}
const emptyTxns = `<div class="empty"><div class="big">${ic('file')}</div>No transactions yet.<br>Make a deposit to get started.</div>`;

function viewOverview() {
  const m = S.me;
  const status = String(m.status || '').toLowerCase();
  return `
  <section class="overview-grid">
    <div class="balance-card">
      <div class="bc-top"><span class="pill pill-glass">${ic('card')} Savings account</span><span class="pill pill-${status}">${esc(m.status)}</span></div>
      <p class="bc-label">Available balance</p>
      <div class="bc-amount"><span>${S.hide ? '&#8377; &bull;&bull;&bull;&bull;&bull;&bull;' : inr(m.balance)}</span>
        <button class="icon-btn" data-action="toggleBal" aria-label="${S.hide ? 'Show' : 'Hide'} balance">${ic(S.hide ? 'eyeoff' : 'eye')}</button></div>
      <div class="bc-bottom">
        <div><small>Account number</small><b>${esc(m.account)} <button class="icon-btn" data-action="copy" data-text="${esc(m.account)}" aria-label="Copy account number">${ic('copy')}</button></b></div>
        <div><small>Customer ID</small><b>${esc(m.customerId)}</b></div>
      </div>
    </div>
    <div class="stat-col">
      <div class="card stat"><span class="ic ic-green">${ic('arrowIn')}</span><div><small>Money in &middot; last 30 days</small><b>${inr(m.moneyIn)}</b></div></div>
      <div class="card stat"><span class="ic ic-red">${ic('arrowOut')}</span><div><small>Money out &middot; last 30 days</small><b>${inr(m.moneyOut)}</b></div></div>
    </div>
  </section>
  <section class="actions">
    <button class="action" data-action="openDeposit"><span class="ic ic-green">${ic('plus')}</span>Deposit</button>
    <button class="action" data-action="openWithdraw"><span class="ic ic-red">${ic('minus')}</span>Withdraw</button>
    <button class="action" data-action="openTransfer"><span class="ic ic-blue">${ic('send')}</span>Transfer</button>
    <button class="action" data-action="nav" data-view="transactions"><span class="ic ic-amber">${ic('file')}</span>Statement</button>
  </section>
  <section class="card">
    <div class="card-head"><h3>Recent transactions</h3><button class="link" data-action="nav" data-view="transactions">View all</button></div>
    ${S.recent.length ? S.recent.map(txnRow).join('') : emptyTxns}
  </section>`;
}

function viewTransactions() {
  if (S.full === null) {
    return `<section class="card" aria-busy="true">${'<div class="txn"><div class="skeleton" style="width:42px;height:42px;border-radius:50%"></div><div class="t"><div class="skeleton" style="width:50%;margin-bottom:8px"></div><div class="skeleton" style="width:30%;height:12px"></div></div><div class="skeleton" style="width:80px"></div></div>'.repeat(5)}</section>`;
  }
  const f = S.txFilter;
  const list = S.full.filter(t => f === 'all' || (f === 'credit' && t.type === 'CREDIT') || (f === 'debit' && t.type === 'DEBIT') || (f === 'failed' && t.status === 'FAILED'));
  const chip = (id, label) => `<button class="chip-btn ${f === id ? 'active' : ''}" data-action="filterTx" data-f="${id}">${label}</button>`;
  return `<section class="card">
    <div class="card-head">
      <div class="filters">${chip('all', 'All')}${chip('credit', 'Money in')}${chip('debit', 'Money out')}${chip('failed', 'Failed')}</div>
      <button class="btn btn-ghost btn-sm" data-action="downloadCsv">${ic('download')} Download CSV</button>
    </div>
    ${list.length ? list.map(txnRow).join('') : emptyTxns}
    <p class="small muted" style="margin-top:12px">Showing up to your latest 100 transactions.</p>
  </section>`;
}

function viewProfile() {
  const m = S.me;
  return `<div class="two-col">
    <section class="card">
      <div class="card-head"><h3>Account details</h3><span class="pill pill-${String(m.status).toLowerCase()}">${esc(m.status)}</span></div>
      <div class="info-grid">
        <div><small>Full name</small><b>${esc(m.name)}</b></div>
        <div><small>Customer ID</small><b>${esc(m.customerId)}</b></div>
        <div><small>Account number</small><b>${esc(m.account)}</b></div>
        <div><small>Date of birth</small><b>${fmtDay(m.dob)}</b></div>
        <div><small>Aadhaar</small><b>${esc(m.aadhaar)}</b></div>
        <div><small>PAN</small><b>${esc(m.pan)}</b></div>
        <div><small>Account opened</small><b>${fmtDay(m.opened)}</b></div>
        <div><small>Balance</small><b>${inr(m.balance)}</b></div>
      </div>
    </section>
    <section class="card">
      <div class="card-head"><h3>Contact details</h3></div>
      <form data-form="profile" novalidate>
        <div class="form-error" role="alert"></div>
        <div class="field"><label for="p-mob">Mobile number</label><input id="p-mob" name="mobile" class="input" inputmode="numeric" maxlength="10" data-digits value="${esc(m.mobile)}"></div>
        <div class="field"><label for="p-email">Email</label><input id="p-email" name="email" class="input" type="email" value="${esc(m.email)}"></div>
        <div class="field"><label for="p-addr">Address</label><textarea id="p-addr" name="address" class="input" rows="3">${esc(m.address)}</textarea></div>
        <button class="btn btn-primary" type="submit">Save changes</button>
      </form>
    </section>
  </div>
  <section class="card danger-zone" style="margin-top:18px">
    <div class="card-head" style="margin:0"><div><h3>Close account</h3><p class="muted small">Your balance must be &#8377;0.00. This cannot be undone.</p></div>
    <button class="btn btn-soft-danger" data-action="openClose">Close my account</button></div>
  </section>`;
}

function viewSecurity() {
  return `<div class="two-col">
    <section class="card">
      <div class="card-head"><h3>Change PIN</h3></div>
      <form data-form="pin" novalidate>
        <div class="form-error" role="alert"></div>
        <div class="field"><label for="s-old">Current PIN</label><input id="s-old" name="oldPin" class="input" type="password" inputmode="numeric" maxlength="4" data-digits autocomplete="off"></div>
        <div class="field"><label for="s-new">New PIN</label><input id="s-new" name="newPin" class="input" type="password" inputmode="numeric" maxlength="4" data-digits autocomplete="new-password"></div>
        <div class="field"><label for="s-conf">Confirm new PIN</label><input id="s-conf" name="confirmPin" class="input" type="password" inputmode="numeric" maxlength="4" data-digits autocomplete="new-password"></div>
        <button class="btn btn-primary" type="submit">Update PIN</button>
      </form>
    </section>
    <section class="card">
      <div class="card-head"><h3>Stay safe</h3></div>
      <ul class="tips">
        <li>Never share your PIN with anyone, including bank staff.</li>
        <li>Avoid obvious PINs like 1234 or your birth year.</li>
        <li>Always sign out when using a shared computer.</li>
        <li>Your session signs out automatically after 20 minutes of inactivity.</li>
        <li>Five wrong PIN attempts lock sign-in for 2 minutes.</li>
      </ul>
    </section>
  </div>`;
}

// ---------------- customer modals
function moneyModal(kind) {
  const cfg = kind === 'deposit'
    ? { title: 'Deposit money', sub: 'Add money to your account instantly.', btn: 'Deposit' }
    : { title: 'Withdraw money', sub: `Available balance: <b>${inr(S.me.balance)}</b>`, btn: 'Withdraw' };
  openModal(`${modalHead(cfg.title, cfg.sub)}
    <form data-form="${kind}" novalidate>
      <div class="form-error" role="alert"></div>
      <div class="field"><label for="amt">Amount</label><div class="money-wrap"><input id="amt" name="amount" class="input input-money" inputmode="decimal" autocomplete="off" placeholder="0.00"></div></div>
      <div class="chips">${[500, 1000, 5000, 10000].map(v => `<button type="button" class="chip-btn" data-action="chip" data-amt="${v}">+${inrShort(v)}</button>`).join('')}</div>
      <div class="modal-actions"><button type="button" class="btn btn-ghost" data-action="closeModal">Cancel</button><button class="btn btn-primary" type="submit">${cfg.btn}</button></div>
    </form>`);
}

function transferModal(prefill) {
  const p = prefill || {};
  openModal(`${modalHead('Transfer money', `Available balance: <b>${inr(S.me.balance)}</b>`)}
    <form data-form="transferReview" novalidate>
      <div class="form-error" role="alert"></div>
      <div class="field"><label for="t-to">Receiver account number</label><input id="t-to" name="to" class="input" placeholder="e.g. SB100002" autocomplete="off" style="text-transform:uppercase" value="${esc(p.to || '')}"></div>
      <div class="field"><label for="amt">Amount</label><div class="money-wrap"><input id="amt" name="amount" class="input input-money" inputmode="decimal" autocomplete="off" placeholder="0.00" value="${esc(p.amount || '')}"></div></div>
      <div class="chips">${[500, 1000, 5000, 10000].map(v => `<button type="button" class="chip-btn" data-action="chip" data-amt="${v}">+${inrShort(v)}</button>`).join('')}</div>
      <div class="modal-actions"><button type="button" class="btn btn-ghost" data-action="closeModal">Cancel</button><button class="btn btn-primary" type="submit">Review transfer</button></div>
    </form>`);
}

function transferReview() {
  const p = S.pending;
  $('.modal').innerHTML = `${modalHead('Confirm transfer', 'Please check the details before sending.')}
    <div class="kv">
      <div class="row"><span>To</span><b>${esc(p.name)}</b></div>
      <div class="row"><span>Account</span><b>${esc(p.to)}</b></div>
      <div class="row"><span>Amount</span><b>${inr(p.amount)}</b></div>
      <div class="row"><span>Balance after</span><b>${inr(Number(S.me.balance) - Number(p.amount))}</b></div>
    </div>
    <div class="form-error" role="alert"></div>
    <div class="modal-actions"><button class="btn btn-ghost" data-action="transferBack">Back</button><button class="btn btn-primary" data-action="confirmTransfer">Confirm &amp; send</button></div>`;
}

function closeAccountModal() {
  openModal(`${modalHead('Close your account?', 'This is permanent. Enter your PIN to confirm. Your balance must be &#8377;0.00.')}
    <form data-form="closeAccount" novalidate>
      <div class="form-error" role="alert"></div>
      <div class="field"><label for="c-pin">PIN</label><input id="c-pin" name="pin" class="input" type="password" inputmode="numeric" maxlength="4" data-digits autocomplete="off"></div>
      <div class="modal-actions"><button type="button" class="btn btn-ghost" data-action="closeModal">Keep account</button><button class="btn btn-danger" type="submit">Close account</button></div>
    </form>`);
}

function downloadCsv() {
  const q = v => '"' + String(v ?? '').replace(/"/g, '""') + '"';
  const lines = [['Date', 'Transaction ID', 'Type', 'Category', 'Description', 'Amount', 'Balance', 'Status'].map(q).join(',')];
  (S.full || []).forEach(t => lines.push([t.txnDate, t.id, t.type, t.category, t.description, t.amount, t.balanceAfter, t.status].map(q).join(',')));
  const blob = new Blob([lines.join('\r\n')], { type: 'text/csv;charset=utf-8' });
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = `statement-${S.me.account}.csv`;
  document.body.appendChild(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(a.href), 1000);
}

// ================================================================= ADMIN
const ADMIN_NAV = [
  ['dashboard', 'Dashboard', 'grid'],
  ['customers', 'Customers', 'users'],
  ['accounts', 'Accounts', 'card'],
  ['transactions', 'Transactions', 'activity'],
  ['search', 'Find customer', 'search'],
];

async function navAdmin(view) {
  S.adminView = view;
  try {
    if (view === 'dashboard') S.admin.summary = await api('/admin/summary');
    else if (view === 'customers') S.admin.customers = await api('/admin/customers');
    else if (view === 'accounts') S.admin.accounts = await api('/admin/accounts');
    else if (view === 'transactions') S.admin.txns = await api('/admin/transactions?limit=100&account=' + encodeURIComponent(S.admin.txAcc));
  } catch (e) { toast(e.message, 'error'); }
  if (S.role === 'ADMIN') { renderAdmin(); window.scrollTo({ top: 0 }); }
}

function renderAdmin() {
  const titles = {
    dashboard: ['Dashboard', 'Bank activity at a glance.'],
    customers: ['Customers', 'Everyone registered with the bank.'],
    accounts: ['Accounts', 'Balances and account status. Freeze or close accounts here.'],
    transactions: ['Transactions', 'Latest transactions across the bank.'],
    search: ['Find customer', 'Search by ID, account, mobile, email or PAN.'],
  };
  const views = { dashboard: adminDashboard, customers: adminCustomers, accounts: adminAccounts, transactions: adminTransactions, search: adminSearch };
  const [t, s] = titles[S.adminView];
  $('#app').innerHTML = shell(ADMIN_NAV, S.adminView, 'adminNav', `<h1>${t}</h1><p class="muted">${s}</p>`, 'Admin', views[S.adminView](), ' <span class="pill pill-glass" style="margin-left:4px">ADMIN</span>');
}

function statusPill(s) { return `<span class="pill pill-${String(s).toLowerCase()}">${esc(s)}</span>`; }

function adminDashboard() {
  const d = S.admin.summary;
  if (!d) return '<div class="card"><div class="skeleton" style="width:40%"></div></div>';
  const td = d.today;
  const byDay = {}; (d.daily || []).forEach(r => { byDay[r.day] = r; });
  const days = [];
  for (let i = 6; i >= 0; i--) { const dt = new Date(); dt.setDate(dt.getDate() - i); days.push({ key: isoLocal(dt), label: dt.toLocaleDateString('en-IN', { day: '2-digit', month: 'short' }) }); }
  const rows = days.map(x => ({ ...x, dep: Number((byDay[x.key] || {}).deposits || 0), wd: Number((byDay[x.key] || {}).withdrawals || 0), tr: Number((byDay[x.key] || {}).transfers || 0) }));
  const max = Math.max(1, ...rows.flatMap(r => [r.dep, r.wd, r.tr]));
  const h = v => Math.max(v > 0 ? 4 : 2, Math.round(v / max * 100));
  const chart = rows.map(r => `<div class="col" title="${esc(r.label)}: deposits ${inr(r.dep)}, withdrawals ${inr(r.wd)}, transfers ${inr(r.tr)}">
      <div class="bars"><div class="bar b-dep" style="height:${h(r.dep)}%"></div><div class="bar b-wd" style="height:${h(r.wd)}%"></div><div class="bar b-tr" style="height:${h(r.tr)}%"></div></div>
      <span class="lbl">${esc(r.label)}</span></div>`).join('');
  const stat = (icon, cls, label, val) => `<div class="card stat"><span class="ic ${cls}">${ic(icon)}</span><div><small>${label}</small><b>${val}</b></div></div>`;
  return `
  <div class="stats-grid">
    ${stat('users', 'ic-blue', 'Customers', d.customers)}
    ${stat('card', 'ic-green', 'Active accounts', d.active)}
    ${stat('lock', 'ic-amber', 'Frozen accounts', d.frozen)}
    ${stat('trend', 'ic-green', 'Total balance held', inrShort(d.totalBalance))}
  </div>
  <div class="two-col">
    <section class="card">
      <div class="card-head"><h3>Today's summary</h3><button class="btn btn-ghost btn-sm" data-action="adminNav" data-view="dashboard">${ic('refresh')} Refresh</button></div>
      <div class="today-grid">
        <div class="cell"><small>Total transactions</small><b>${td.total}</b></div>
        <div class="cell"><small>Successful</small><b style="color:var(--green)">${td.successful}</b></div>
        <div class="cell"><small>Failed</small><b style="color:var(--red)">${td.failed}</b></div>
        <div class="cell"><small>Deposits</small><b>${inrShort(td.deposits)}</b></div>
        <div class="cell"><small>Withdrawals</small><b>${inrShort(td.withdrawals)}</b></div>
        <div class="cell"><small>Transfers</small><b>${inrShort(td.transfers)}</b></div>
      </div>
    </section>
    <section class="card">
      <div class="card-head"><h3>Last 7 days</h3>
        <div class="legend"><span style="--c:var(--green)">Deposits</span><span style="--c:var(--red)">Withdrawals</span><span style="--c:var(--blue)">Transfers</span></div></div>
      <div class="chart">${chart}</div>
    </section>
  </div>`;
}

function adminCustomers() {
  const rows = S.admin.customers.map(c => `<tr>
    <td><b>${esc(c.customerId)}</b></td><td>${esc(c.name)}</td><td>${esc(c.mobile)}</td><td>${esc(c.email)}</td>
    <td>${esc(c.account || '-')}</td><td>${esc(c.pan)}</td><td>${fmtDay(c.joined)}</td></tr>`).join('');
  return `<section class="card">
    <div class="card-head"><div class="toolbar"><input class="input" data-filter="tbl-cust" placeholder="Filter customers..." aria-label="Filter customers"></div>
      <span class="muted small">${S.admin.customers.length} customers</span></div>
    <div class="table-wrap"><table class="tbl" id="tbl-cust"><thead><tr><th>Customer ID</th><th>Name</th><th>Mobile</th><th>Email</th><th>Account</th><th>PAN</th><th>Joined</th></tr></thead>
    <tbody>${rows || '<tr><td colspan="7" class="empty">No customers yet.</td></tr>'}</tbody></table></div></section>`;
}

function actionButtons(account, status, balance) {
  const b = [];
  if (status === 'ACTIVE') b.push(`<button class="btn btn-soft btn-sm" data-action="adminStatus" data-acc="${esc(account)}" data-status="FROZEN">Freeze</button>`);
  if (status === 'FROZEN') b.push(`<button class="btn btn-soft btn-sm" data-action="adminStatus" data-acc="${esc(account)}" data-status="ACTIVE">Unfreeze</button>`);
  if (status !== 'CLOSED') b.push(`<button class="btn btn-soft-danger btn-sm" data-action="adminClose" data-acc="${esc(account)}" data-bal="${esc(balance)}">Close</button>`);
  return b.join('');
}

function adminAccounts() {
  const rows = S.admin.accounts.map(a => `<tr>
    <td><b>${esc(a.account)}</b></td><td>${esc(a.customerId)}</td><td>${esc(a.name)}</td>
    <td class="num">${inr(a.balance)}</td><td>${statusPill(a.status)}</td><td>${fmtDay(a.opened)}</td>
    <td><div class="row-actions">${actionButtons(a.account, a.status, a.balance)}</div></td></tr>`).join('');
  return `<section class="card">
    <div class="card-head"><div class="toolbar"><input class="input" data-filter="tbl-acc" placeholder="Filter accounts..." aria-label="Filter accounts"></div>
      <span class="muted small">${S.admin.accounts.length} accounts</span></div>
    <div class="table-wrap"><table class="tbl" id="tbl-acc"><thead><tr><th>Account</th><th>Customer</th><th>Name</th><th class="num">Balance</th><th>Status</th><th>Opened</th><th></th></tr></thead>
    <tbody>${rows || '<tr><td colspan="7" class="empty">No accounts yet.</td></tr>'}</tbody></table></div></section>`;
}

function adminTransactions() {
  const rows = S.admin.txns.map(t => {
    const cr = t.type === 'CREDIT';
    return `<tr><td><b>${esc(t.id)}</b></td><td>${esc(t.account)}</td><td>${fmtDateTime(t.txnDate)}</td>
      <td>${esc(t.category)}</td><td><span class="${cr ? 'amt cr' : ''}">${esc(t.type)}</span></td>
      <td class="num">${inr(t.amount)}</td><td><span class="pill pill-${t.status === 'SUCCESS' ? 'success' : 'failed'}">${esc(t.status)}</span></td></tr>`;
  }).join('');
  return `<section class="card">
    <form data-form="adminTx" class="card-head" novalidate>
      <div class="toolbar"><input class="input" name="account" value="${esc(S.admin.txAcc)}" placeholder="Account number (optional)" aria-label="Account number" style="text-transform:uppercase">
      <button class="btn btn-primary btn-sm" type="submit">${ic('search')} Search</button></div>
      <span class="muted small">${S.admin.txns.length} shown</span>
    </form>
    <div class="table-wrap"><table class="tbl"><thead><tr><th>Txn ID</th><th>Account</th><th>Date</th><th>Category</th><th>Type</th><th class="num">Amount</th><th>Status</th></tr></thead>
    <tbody>${rows || '<tr><td colspan="7" class="empty">No transactions found.</td></tr>'}</tbody></table></div></section>`;
}

function adminSearch() {
  const res = S.admin.search;
  let out = '';
  if (res) {
    out = res.length ? res.map(c => `<section class="card" style="margin-top:18px">
      <div class="card-head"><h3>Customer found</h3>${statusPill(c.status)}</div>
      <div class="info-grid">
        <div><small>Customer ID</small><b>${esc(c.customerId)}</b></div><div><small>Name</small><b>${esc(c.name)}</b></div>
        <div><small>Mobile</small><b>${esc(c.mobile)}</b></div><div><small>Email</small><b>${esc(c.email)}</b></div>
        <div><small>Address</small><b>${esc(c.address)}</b></div><div><small>PAN</small><b>${esc(c.pan)}</b></div>
        <div><small>Account</small><b>${esc(c.account)}</b></div><div><small>Balance</small><b>${inr(c.balance)}</b></div>
      </div>
      <div class="row-actions" style="margin-top:18px;justify-content:flex-start">${actionButtons(c.account, c.status, c.balance)}</div></section>`).join('')
      : `<section class="card" style="margin-top:18px"><div class="empty"><div class="big">${ic('search')}</div>No customer found.</div></section>`;
  }
  return `<section class="card">
    <form data-form="adminSearch" novalidate>
      <div class="form-error" role="alert"></div>
      <div class="grid-2">
        <div class="field"><label for="sb">Search by</label><select id="sb" name="by" class="input">
          <option value="id">Customer ID</option><option value="account">Account number</option><option value="mobile">Mobile number</option><option value="email">Email</option><option value="pan">PAN</option></select></div>
        <div class="field"><label for="sv">Value</label><input id="sv" name="value" class="input" autocomplete="off"></div>
      </div>
      <button class="btn btn-primary" type="submit">${ic('search')} Search</button>
    </form></section>${out}`;
}

// ================================================================= FORMS
const forms = {
  async login(d) {
    const r = await api('/login', { method: 'POST', body: { account: d.account, pin: d.pin } });
    setSession(r.token, 'CUSTOMER'); S.prefill = '';
    await loadCustomer();
    toast('Welcome back, ' + firstName(r.name));
  },
  async adminLogin(d) {
    const r = await api('/admin/login', { method: 'POST', body: d });
    setSession(r.token, 'ADMIN');
    await navAdmin('dashboard');
    toast('Signed in as admin');
  },
  async register(d) {
    S.registered = await api('/register', { method: 'POST', body: d });
    renderAuth();
  },
  async deposit(d) {
    const r = await api('/deposit', { method: 'POST', body: { amount: d.amount } });
    showReceipt('Deposit successful', [['Amount', inr(r.amount)], ['New balance', inr(r.balance)], ['Transaction ID', r.txnId], ['Date', fmtDateTime(r.date)]]);
    await refreshCustomer();
  },
  async withdraw(d) {
    const r = await api('/withdraw', { method: 'POST', body: { amount: d.amount } });
    showReceipt('Withdrawal successful', [['Amount', inr(r.amount)], ['New balance', inr(r.balance)], ['Transaction ID', r.txnId], ['Date', fmtDateTime(r.date)]]);
    await refreshCustomer();
  },
  async transferReview(d) {
    const to = String(d.to || '').trim().toUpperCase();
    const amount = String(d.amount || '').replace(/,/g, '').trim();
    if (!to) throw new Error("Enter the receiver's account number.");
    if (!(Number(amount) > 0)) throw new Error('Please enter a valid amount.');
    const info = await api('/lookup?account=' + encodeURIComponent(to));
    S.pending = { to, amount, name: info.name };
    transferReview();
  },
  async profile(d) {
    S.me = await api('/profile', { method: 'POST', body: d });
    toast('Profile updated');
    renderCustomer();
  },
  async pin(d, f) {
    await api('/pin', { method: 'POST', body: d });
    f.reset();
    toast('PIN changed successfully');
  },
  async closeAccount(d) {
    await api('/close', { method: 'POST', body: { pin: d.pin } });
    closeModal(); clearSession(); S.authTab = 'login'; renderAuth();
    toast('Your account has been closed.');
  },
  async adminTx(d) {
    S.admin.txAcc = String(d.account || '').trim().toUpperCase();
    await navAdmin('transactions');
  },
  async adminSearch(d) {
    S.admin.search = await api(`/admin/search?by=${encodeURIComponent(d.by)}&value=${encodeURIComponent(d.value)}`);
    renderAdmin();
  },
};

document.addEventListener('submit', async e => {
  const f = e.target.closest('form[data-form]');
  if (!f) return;
  e.preventDefault();
  const btn = f.querySelector('button[type=submit]');
  const err = f.querySelector('.form-error');
  if (err) err.textContent = '';
  setBusy(btn, true);
  try {
    await forms[f.dataset.form](Object.fromEntries(new FormData(f)), f);
  } catch (ex) {
    if (err && err.isConnected) err.textContent = ex.message; else toast(ex.message, 'error');
  } finally {
    setBusy(btn, false);
  }
});

// ================================================================= ACTIONS
async function adminChangeStatus(acc, status) {
  const freeze = status === 'FROZEN';
  const ok = await confirmBox({
    title: freeze ? 'Freeze account?' : 'Unfreeze account?',
    message: freeze ? `${acc} will not be able to sign in or transact until unfrozen.` : `${acc} will be able to sign in and transact again.`,
    confirmText: freeze ? 'Freeze' : 'Unfreeze', danger: freeze,
  });
  if (!ok) return;
  try {
    await api('/admin/status', { method: 'POST', body: { account: acc, status } });
    toast(`Account ${acc} is now ${status}`);
    await refreshAdminView();
  } catch (e) { toast(e.message, 'error'); }
}

async function adminCloseAccount(acc, bal) {
  if (Number(bal) !== 0) { toast(`Cannot close ${acc}: balance is ${inr(bal)}. It must be zero.`, 'error'); return; }
  const ok = await confirmBox({ title: 'Close account?', message: `${acc} will be permanently closed. This cannot be undone.`, confirmText: 'Close account', danger: true });
  if (!ok) return;
  try {
    await api('/admin/close', { method: 'POST', body: { account: acc } });
    toast(`Account ${acc} closed`);
    await refreshAdminView();
  } catch (e) { toast(e.message, 'error'); }
}

async function refreshAdminView() {
  if (S.adminView === 'search' && S.admin.search && S.admin.search.length) {
    const first = S.admin.search[0];
    try { S.admin.search = await api(`/admin/search?by=account&value=${encodeURIComponent(first.account)}`); } catch (e) { /* ignore */ }
    renderAdmin();
  } else {
    await navAdmin(S.adminView);
  }
}

const actions = {
  authTab(el) { S.authTab = el.dataset.tab; S.registered = null; renderAuth(); },
  goLogin() { S.prefill = S.registered ? S.registered.account : ''; S.registered = null; S.authTab = 'login'; renderAuth(); },
  nav(el) { navCustomer(el.dataset.view); },
  adminNav(el) { navAdmin(el.dataset.view); },
  async logout() {
    try { await api('/logout', { method: 'POST' }); } catch (e) { /* ignore */ }
    clearSession(); S.registered = null; S.authTab = 'login'; renderAuth();
    toast('You have been signed out');
  },
  toggleBal() { S.hide = !S.hide; renderCustomer(); },
  copy(el) { copyText(el.dataset.text); },
  openDeposit() { moneyModal('deposit'); },
  openWithdraw() { moneyModal('withdraw'); },
  openTransfer() { transferModal(); },
  openClose() { closeAccountModal(); },
  closeModal() { closeModal(); },
  overlay(el, e) { if (e.target === el) closeModal(); },
  chip(el) {
    const input = $('#amt', el.closest('.modal'));
    input.value = ((Number(String(input.value).replace(/,/g, '')) || 0) + Number(el.dataset.amt)).toString();
    input.focus();
  },
  transferBack() { transferModal(S.pending); },
  async confirmTransfer(el) {
    const err = $('.modal .form-error');
    err.textContent = ''; setBusy(el, true);
    try {
      const r = await api('/transfer', { method: 'POST', body: { to: S.pending.to, amount: S.pending.amount } });
      showReceipt('Transfer successful', [['To', S.pending.name + ' (' + r.to + ')'], ['Amount', inr(r.amount)], ['New balance', inr(r.balance)], ['Transaction ID', r.txnId], ['Date', fmtDateTime(r.date)]]);
      await refreshCustomer();
    } catch (e) { if (err.isConnected) err.textContent = e.message; else toast(e.message, 'error'); }
    finally { setBusy(el, false); }
  },
  confirmYes() { const r = S._confirm; S._confirm = null; closeModal(); if (r) r(true); },
  filterTx(el) { S.txFilter = el.dataset.f; renderCustomer(); },
  downloadCsv() { downloadCsv(); },
  adminStatus(el) { adminChangeStatus(el.dataset.acc, el.dataset.status); },
  adminClose(el) { adminCloseAccount(el.dataset.acc, el.dataset.bal); },
};

document.addEventListener('click', e => {
  const el = e.target.closest('[data-action]');
  if (!el || !actions[el.dataset.action]) return;
  actions[el.dataset.action](el, e);
});

document.addEventListener('input', e => {
  const t = e.target;
  if (t.matches('[data-digits]')) t.value = t.value.replace(/\D/g, '');
  if (t.matches('[data-upper]')) t.value = t.value.toUpperCase().replace(/[^A-Z0-9]/g, '');
  if (t.matches('[data-filter]')) {
    const q = t.value.toLowerCase();
    $$('#' + t.dataset.filter + ' tbody tr').forEach(tr => { tr.hidden = !tr.textContent.toLowerCase().includes(q); });
  }
});

document.addEventListener('keydown', e => { if (e.key === 'Escape' && $('#modal-root .overlay')) closeModal(); });

// ================================================================= BOOT
(async function boot() {
  if (S.token && S.role === 'CUSTOMER') {
    try { await loadCustomer(); return; } catch (e) { clearSession(); }
  } else if (S.token && S.role === 'ADMIN') {
    try { await navAdmin('dashboard'); if (S.role === 'ADMIN') return; } catch (e) { clearSession(); }
  }
  renderAuth();
})();
