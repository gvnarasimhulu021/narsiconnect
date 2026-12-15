import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Client } from '@stomp/stompjs';
import { api, fileUrl, getStoredUser, getToken, setStoredUser, setToken, wsUrl } from './api/client';
import AuthPage from './pages/AuthPage';
import AdminDashboard from './pages/AdminDashboard';
import Avatar from './components/Avatar';

function fmtTime(d) {
  if (!d) return '';
  return new Date(d).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}
function statusText(u) {
  if (!u) return '';
  if (u.typing) return 'typing…';
  if (u.online) return 'online';
  if (u.lastSeen) return `last seen ${new Date(u.lastSeen).toLocaleString([], { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' })}`;
  return 'offline';
}
function lastMsgPreview(m) {
  if (!m) return '';
  if (m.type === 'image') return '📷 Photo';
  if (m.type === 'file') return `📄 ${m.fileName || 'File'}`;
  return m.content || '';
}

export default function App() {
  const [me, setMe] = useState(() => getStoredUser());
  const [contacts, setContacts] = useState([]);
  const [activeId, setActiveId] = useState(null);
  const [messagesByUser, setMessagesByUser] = useState({});
  const [draft, setDraft] = useState('');
  const [mobileOpen, setMobileOpen] = useState(false);
  const [loadingContacts, setLoadingContacts] = useState(false);
  const [profileOpen, setProfileOpen] = useState(false);
  const [infoOpen, setInfoOpen] = useState(false);
  const [call, setCall] = useState(null); // {user, video, status}
  const [theme, setTheme] = useState(() => localStorage.getItem('nc_theme') || '');
  const [query, setQuery] = useState('');
  const [searchResults, setSearchResults] = useState([]);
  const [searching, setSearching] = useState(false);
  const msgsEndRef = useRef(null);
  const fileRef = useRef(null);
  const clientRef = useRef(null);
  const activeIdRef = useRef(null);
  const meRef = useRef(null);

  useEffect(() => { activeIdRef.current = activeId; }, [activeId]);
  useEffect(() => { meRef.current = me; }, [me]);

  useEffect(() => {
    const root = document.documentElement;
    if (theme) { root.dataset.theme = theme; localStorage.setItem('nc_theme', theme); }
    else { delete root.dataset.theme; localStorage.removeItem('nc_theme'); }
  }, [theme]);

  const active = useMemo(() => contacts.find(c => c.user.id === activeId)?.user || null, [contacts, activeId]);
  const activeMessages = messagesByUser[activeId] || [];
  const filteredContacts = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return contacts;
    return contacts.filter(c => {
      const u = c.user || {};
      return (u.name || '').toLowerCase().includes(q) || (u.handle || '').toLowerCase().includes(q);
    });
  }, [contacts, query]);

  useEffect(() => {
    const q = query.trim();
    if (q.length < 2) { setSearchResults([]); setSearching(false); return; }
    let cancelled = false;
    setSearching(true);
    const t = setTimeout(async () => {
      try {
        const res = await api(`/api/users/search?q=${encodeURIComponent(q)}`);
        if (!cancelled) setSearchResults(res || []);
      } catch {
        if (!cancelled) setSearchResults([]);
      } finally {
        if (!cancelled) setSearching(false);
      }
    }, 250);
    return () => { cancelled = true; clearTimeout(t); };
  }, [query]);

  const refreshContacts = useCallback(async () => {
    if (!getToken()) return;
    setLoadingContacts(true);
    try {
      const data = await api('/api/contacts');
      setContacts(prev => {
        const mapped = data.map(c => ({ ...c, user: { ...c.user, typing: prev.find(p => p.user.id === c.user.id)?.user?.typing || false } }));
        const active = activeIdRef.current;
        if (active && !mapped.some(c => c.user.id === active)) {
          const existing = prev.find(c => c.user.id === active);
          if (existing) mapped.unshift({ ...existing, unread: 0 });
        }
        return mapped;
      });
    } catch (e) {
      if (e.status === 401 || e.status === 403) logout();
    } finally {
      setLoadingContacts(false);
    }
  }, []);

  function logout() {
    setToken(null); setStoredUser(null); setMe(null); setContacts([]); setMessagesByUser({}); setActiveId(null);
    if (clientRef.current) { try { clientRef.current.deactivate(); } catch {} clientRef.current = null; }
  }

  const openChat = useCallback(async (user) => {
    setActiveId(user.id);
    setMobileOpen(true);
    setContacts(prev => {
      const exists = prev.some(c => c.user.id === user.id);
      const base = exists ? prev : [{ user: { ...user, typing: false }, lastMessage: null, unread: 0 }, ...prev];
      return base.map(c => c.user.id === user.id ? { ...c, unread: 0 } : c);
    });
    try {
      const msgs = await api(`/api/messages/${user.id}`);
      setMessagesByUser(prev => ({ ...prev, [user.id]: msgs }));
      refreshContacts();
    } catch (e) {
      console.error(e);
    }
  }, [refreshContacts]);

  useEffect(() => {
    if (me) refreshContacts();
  }, [me, refreshContacts]);

  // websocket
  useEffect(() => {
    if (!me) return;
    const client = new Client({
      brokerURL: wsUrl(),
      connectHeaders: { Authorization: `Bearer ${getToken()}` },
      reconnectDelay: 3000,
      debug: () => {},
    });
    client.onConnect = () => {
      client.subscribe('/user/queue/messages', (frame) => {
        const msg = JSON.parse(frame.body);
        const myId = meRef.current?.id;
        const otherId = msg.senderId === myId ? msg.receiverId : msg.senderId;
        setMessagesByUser(prev => {
          const list = prev[otherId] || [];
          if (list.some(m => m.id === msg.id)) return prev;
          return { ...prev, [otherId]: [...list, msg] };
        });
        setContacts(prev => {
          const exists = prev.some(c => c.user.id === otherId);
          if (!exists) { refreshContacts(); return prev; }
          return prev.map(c => {
            if (c.user.id !== otherId) return c;
            const isActive = activeIdRef.current === otherId;
            const unread = (msg.receiverId === myId && !isActive) ? (c.unread || 0) + 1 : (isActive ? 0 : c.unread);
            return { ...c, lastMessage: msg, unread };
          }).sort((a,b) => {
            const ta = a.lastMessage?.createdAt ? new Date(a.lastMessage.createdAt).getTime() : 0;
            const tb = b.lastMessage?.createdAt ? new Date(b.lastMessage.createdAt).getTime() : 0;
            return tb - ta;
          });
        });
        if (msg.senderId === otherId && activeIdRef.current === otherId) {
          api(`/api/messages/${otherId}/read`, { method: 'POST' }).catch(() => {});
        }
      });
      client.subscribe('/user/queue/status', (frame) => {
        const payload = JSON.parse(frame.body);
        if ((payload.type === 'read' || payload.type === 'delivered') && payload.messageIds) {
          const status = payload.type === 'read' ? 2 : 1;
          setMessagesByUser(prev => {
            const next = { ...prev };
            for (const k of Object.keys(next)) {
              next[k] = next[k].map(m => payload.messageIds.includes(m.id) ? { ...m, status: Math.max(m.status, status) } : m);
            }
            return next;
          });
        }
      });
      client.subscribe('/topic/presence', (frame) => {
        const p = JSON.parse(frame.body);
        setContacts(prev => prev.map(c => c.user.id === p.userId ? { ...c, user: { ...c.user, online: p.online, lastSeen: p.lastSeen } } : c));
      });
      client.subscribe('/topic/profile', (frame) => {
        const u = JSON.parse(frame.body);
        setContacts(prev => prev.map(c => c.user.id === u.id ? { ...c, user: { ...c.user, ...u } } : c));
        if (meRef.current?.id === u.id) { setMe(u); setStoredUser(u); }
      });
      refreshContacts();
    };
    client.activate();
    clientRef.current = client;
    return () => { try { client.deactivate(); } catch {} };
  }, [me?.id]); // eslint-disable-line

  useEffect(() => {
    msgsEndRef.current?.scrollIntoView({ block: 'end' });
  }, [activeId, activeMessages.length]);

  async function sendText() {
    const text = draft.trim();
    if (!text || !active) return;
    setDraft('');
    try {
      const msg = await api('/api/messages', { method: 'POST', body: JSON.stringify({ receiverId: active.id, type: 'text', content: text }) });
      setMessagesByUser(prev => {
        const list = prev[active.id] || [];
        if (list.some(m => m.id === msg.id)) return prev;
        return { ...prev, [active.id]: [...list, msg] };
      });
      setContacts(prev => prev.map(c => c.user.id === active.id ? { ...c, lastMessage: msg } : c)
        .sort((a,b)=> (new Date(b.lastMessage?.createdAt||0)) - (new Date(a.lastMessage?.createdAt||0))));
    } catch (e) {
      alert(e.message || 'Failed to send');
    }
  }

  async function handleFile(e) {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file || !active) return;
    try {
      const form = new FormData();
      form.append('file', file);
      const up = await api('/api/files/upload', { method: 'POST', body: form });
      const msg = await api('/api/messages', { method: 'POST', body: JSON.stringify({
        receiverId: active.id,
        type: up.type === 'image' ? 'image' : 'file',
        content: '',
        fileName: up.name,
        fileSize: up.size,
        fileUrl: up.url,
      }) });
      setMessagesByUser(prev => {
        const list = prev[active.id] || [];
        if (list.some(m => m.id === msg.id)) return prev;
        return { ...prev, [active.id]: [...list, msg] };
      });
      setContacts(prev => prev.map(c => c.user.id === active.id ? { ...c, lastMessage: msg } : c)
        .sort((a,b)=> (new Date(b.lastMessage?.createdAt||0)) - (new Date(a.lastMessage?.createdAt||0))));
    } catch (err) {
      alert(err.message || 'Upload failed');
    }
  }

  function startCall(user, video) {
    setCall({ user, video, status: 'Calling…' });
  }

  useEffect(() => {
    if (!call) return;
    const t1 = setTimeout(() => setCall(c => c ? { ...c, status: call.user.online ? 'Ringing…' : 'Ringing… (offline)' } : c), 1200);
    const t2 = setTimeout(() => setCall(c => c ? { ...c, status: call.user.online ? 'Connected (demo)' : 'No answer' } : c), 4000);
    return () => { clearTimeout(t1); clearTimeout(t2); };
  }, [call?.user?.id, call?.video]); // eslint-disable-line

  function toggleTheme() {
    const isDark = (theme === 'dark') || (!theme && window.matchMedia('(prefers-color-scheme: dark)').matches);
    setTheme(isDark ? 'light' : 'dark');
  }

  if (!me) return <AuthPage onAuth={(u) => { setMe(u); }} />;
  if (me.role === 'ADMIN') return <AdminDashboard me={me} onLogout={logout} />;

  return (
    <div id="app">
      <div id="side">
        <div className="top">
          <button id="meb" onClick={() => setProfileOpen(true)} title="Profile" style={{padding:0}}><Avatar user={me} size={40} /></button>
          <b id="meN" style={{overflow:'hidden',textOverflow:'ellipsis',whiteSpace:'nowrap'}}>{me.name}</b>
          <span className="sp"></span>
          <button className="ib" onClick={toggleTheme} title="Theme">◐</button>
          <button className="ib" onClick={logout} title="Log out">⏻</button>
        </div>
        <div style={{padding:'8px 12px', borderBottom:'1px solid var(--line)', background:'var(--panel)'}}>
          <input
            type="text"
            value={query}
            onChange={e => setQuery(e.target.value)}
            placeholder="Search by name or email/phone to start chat"
            style={{borderRadius:20, padding:'9px 12px'}}
          />
        </div>
        <div id="list">
          {loadingContacts && contacts.length === 0 && <div className="empty-state">Loading chats…</div>}
          {!loadingContacts && contacts.length === 0 && !query.trim() && <div className="empty-state">No chats yet. Search by name or email/phone to start a conversation.</div>}

          {query.trim().length >= 2 && (
            <>
              <div style={{padding:'10px 14px', fontSize:12, color:'var(--muted)', fontWeight:700, textTransform:'uppercase'}}>Search results</div>
              {searching && <div className="empty-state">Searching…</div>}
              {!searching && searchResults.length === 0 && <div className="empty-state">No user found.</div>}
              {searchResults.map(u => (
                <div key={`s-${u.id}`} className={`row ${activeId === u.id ? 'on' : ''}`} onClick={() => { openChat(u); }}>
                  <div className={`dot ${u.online ? 'on' : ''}`}><Avatar user={u} size={48} /></div>
                  <div className="m">
                    <div className="n"><span>{u.name}</span></div>
                    <div className="l"><span>{u.handle}</span></div>
                    <div style={{fontSize:12, color:'var(--muted)', marginTop:2}}>{u.about || ''}</div>
                  </div>
                </div>
              ))}
              <div style={{padding:'10px 14px', fontSize:12, color:'var(--muted)', fontWeight:700, textTransform:'uppercase', borderTop:'1px solid var(--line)'}}>Your chats</div>
            </>
          )}

          {!loadingContacts && query.trim() && query.trim().length < 2 && filteredContacts.length === 0 && contacts.length > 0 && <div className="empty-state">Type at least 2 characters to search users.</div>}
          {!loadingContacts && contacts.length > 0 && filteredContacts.length === 0 && query.trim().length >= 2 && <div className="empty-state">No matching chats.</div>}
          {filteredContacts.map(c => {
            const u = c.user;
            const m = c.lastMessage;
            const preview = m ? ((m.senderId === me.id ? (m.status === 2 ? '✓✓ ' : m.status === 1 ? '✓✓ ' : '✓ ') : '') + lastMsgPreview(m)) : (u.about || u.handle);
            return (
              <div key={u.id} className={`row ${activeId === u.id ? 'on' : ''}`} onClick={() => openChat(u)}>
                <div className={`dot ${u.online ? 'on' : ''}`}><Avatar user={u} size={48} /></div>
                <div className="m">
                  <div className="n"><span>{u.name}</span><small>{m ? fmtTime(m.createdAt) : ''}</small></div>
                  <div className="l">
                    <span>{u.typing ? <i style={{color:'var(--accent)'}}>typing…</i> : preview}</span>
                    {c.unread > 0 && <span className="bd">{c.unread}</span>}
                  </div>
                  <div style={{fontSize:12, color:'var(--muted)', marginTop:2, overflow:'hidden', textOverflow:'ellipsis', whiteSpace:'nowrap'}}>{u.handle}</div>
                </div>
              </div>
            );
          })}
        </div>
      </div>

      <div id="main" className={mobileOpen ? 'open' : ''}>
        {!active ? (
          <div id="empty">
            <div>
              <h2 style={{color:'var(--accent)', marginBottom: 8}}>NarsiConnect</h2>
              Select a chat to start messaging.<br />Real-time messages, photos, files, and calls.
            </div>
          </div>
        ) : (
          <div id="chat">
            <div className="top" id="hd" onClick={() => setInfoOpen(true)}>
              <button className="ib back" onClick={(e) => { e.stopPropagation(); setMobileOpen(false); setActiveId(null); }}>←</button>
              <Avatar user={active} size={40} />
              <div className="m">
                <b>{active.name}</b>
                <small>{statusText(active)}</small>
              </div>
              <button className="ib" title="Voice call" onClick={(e) => { e.stopPropagation(); startCall(active, false); }}>📞</button>
              <button className="ib" title="Video call" onClick={(e) => { e.stopPropagation(); startCall(active, true); }}>🎥</button>
            </div>

            <div id="msgs">
              {activeMessages.map(m => {
                const mine = m.senderId === me.id;
                return (
                  <div key={m.id} className={`b ${mine ? 'me' : 'th'}`}>
                    {m.type === 'image' && m.fileUrl && <img src={fileUrl(m.fileUrl)} alt={m.fileName || 'image'} />}
                    {m.type === 'file' && (
                      <a className="file" href={fileUrl(m.fileUrl)} target="_blank" rel="noreferrer">
                        <span>📄</span>
                        <div>{m.fileName || 'File'}<small>{m.fileSize || ''}</small></div>
                      </a>
                    )}
                    {m.type === 'text' && <span>{m.content}</span>}
                    {m.type === 'image' && m.content ? <div>{m.content}</div> : null}
                    <div className="mt">
                      {fmtTime(m.createdAt)}
                      {mine && <span className={`tk ${m.status === 2 ? 'r' : ''}`}>{m.status === 0 ? '✓' : '✓✓'}</span>}
                    </div>
                  </div>
                );
              })}
              <div ref={msgsEndRef} />
            </div>

            <div id="bar">
              <button className="ib" title="Attach" onClick={() => fileRef.current?.click()}>📎</button>
              <input type="file" ref={fileRef} className="hide" onChange={handleFile} />
              <input type="text" value={draft} onChange={e => setDraft(e.target.value)} placeholder="Type a message" autoComplete="off"
                onKeyDown={e => { if (e.key === 'Enter') { e.preventDefault(); sendText(); } }} />
              <button className="send" onClick={sendText} title="Send">➤</button>
            </div>
          </div>
        )}
      </div>

      {profileOpen && <ProfileModal me={me} onClose={() => setProfileOpen(false)} onSaved={(u) => { setMe(u); setStoredUser(u); setProfileOpen(false); }} />}
      {infoOpen && active && <InfoModal user={active} onClose={() => setInfoOpen(false)} />}
      {call && <CallModal call={call} onClose={() => setCall(null)} />}
    </div>
  );
}

function InfoModal({ user, onClose }) {
  return (
    <div className="ov" onClick={(e) => { if (e.target === e.currentTarget) onClose(); }}>
      <div className="sheet">
        <Avatar user={user} size={96} />
        <h3>{user.name}</h3>
        <div>{statusText(user)}</div>
        <div className="ab">About: {user.about || '—'}</div>
        <button className="btn g" onClick={onClose}>Close</button>
      </div>
    </div>
  );
}

function ProfileModal({ me, onClose, onSaved }) {
  const [name, setName] = useState(me.name || '');
  const [about, setAbout] = useState(me.about || '');
  const [avatarData, setAvatarData] = useState(me.avatarData || '');
  const [saving, setSaving] = useState(false);
  const [err, setErr] = useState('');
  const fileRef = useRef(null);

  function onPhoto(e) {
    const f = e.target.files?.[0];
    e.target.value = '';
    if (!f) return;
    const reader = new FileReader();
    reader.onload = () => {
      const img = new Image();
      img.onload = () => {
        const canvas = document.createElement('canvas');
        const size = 160;
        canvas.width = size; canvas.height = size;
        const ctx = canvas.getContext('2d');
        const s = Math.min(img.width, img.height);
        ctx.drawImage(img, (img.width - s) / 2, (img.height - s) / 2, s, s, 0, 0, size, size);
        setAvatarData(canvas.toDataURL('image/jpeg', 0.8));
      };
      img.src = reader.result;
    };
    reader.readAsDataURL(f);
  }

  async function save() {
    setSaving(true); setErr('');
    try {
      const u = await api('/api/users/me', { method: 'PUT', body: JSON.stringify({ name: name.trim() || me.name, about: about.trim() || me.about, avatarData }) });
      onSaved(u);
    } catch (e) { setErr(e.message || 'Save failed'); }
    finally { setSaving(false); }
  }

  const previewUser = { ...me, name: name || me.name, avatarData };
  return (
    <div className="ov" onClick={(e) => { if (e.target === e.currentTarget) onClose(); }}>
      <div className="sheet">
        <Avatar user={previewUser} size={96} />
        <button className="link" type="button" onClick={() => fileRef.current?.click()}>Change profile photo</button>
        <input type="file" accept="image/*" ref={fileRef} className="hide" onChange={onPhoto} />
        <input value={name} onChange={e => setName(e.target.value)} placeholder="Name" />
        <input value={about} onChange={e => setAbout(e.target.value)} placeholder="About" />
        {err && <div className="err">{err}</div>}
        <div className="ro">
          <button className="btn g" onClick={onClose} type="button">Cancel</button>
          <button className="btn" onClick={save} disabled={saving} type="button">{saving ? 'Saving…' : 'Save'}</button>
        </div>
      </div>
    </div>
  );
}

function CallModal({ call, onClose }) {
  const [muted, setMuted] = useState(false);
  const [camOff, setCamOff] = useState(false);
  return (
    <div className="ov callov">
      <Avatar user={call.user} size={110} />
      <h2 style={{margin:0}}>{call.user.name}</h2>
      <div style={{minHeight:24, fontSize:18}}>{call.status}</div>
      <div className="cb">
        <button onClick={() => setMuted(m => !m)} title="Mute">{muted ? '🔇' : '🎤'}</button>
        {call.video && <button onClick={() => setCamOff(c => !c)} title="Camera">{camOff ? '🚫' : '📷'}</button>}
        <button className="end" onClick={onClose} title="End">✕</button>
      </div>
      <small style={{opacity:.65, marginTop:24}}>Call UI is simulated in this version (no WebRTC media relay yet).</small>
    </div>
  );
}
