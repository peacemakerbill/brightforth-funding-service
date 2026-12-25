/* Generated from the controllers of this service: every endpoint, with its access rule and a sample request. */
const ENDPOINTS = [{"m":"GET","p":"/api/v1/admin/campaigns","g":"Admin campaigns","d":"","a":"COMPLIANCE, FINANCE or ADMIN","b":null,"q":[["status",true,"UNDER_REVIEW"]],"f":[]},{"m":"POST","p":"/api/v1/admin/campaigns/{id}/decision","g":"Admin campaigns","d":"","a":"COMPLIANCE or ADMIN","b":{"approve":false},"q":[],"f":[]},{"m":"POST","p":"/api/v1/admin/campaigns/{id}/documents/{docId}/review","g":"Admin campaigns","d":"","a":"COMPLIANCE or ADMIN","b":{"verify":false,"note":"Hello from Postman"},"q":[],"f":[]},{"m":"POST","p":"/api/v1/admin/campaigns/{id}/milestones/{index}/release","g":"Admin campaigns","d":"","a":"FINANCE or ADMIN","b":null,"q":[],"f":[]},{"m":"POST","p":"/api/v1/admin/campaigns/{id}/refund","g":"Admin campaigns","d":"Cancels a campaign that has released nothing and returns every contribution.","a":"FINANCE or ADMIN","b":null,"q":[],"f":[]},{"m":"POST","p":"/api/v1/admin/contributions/resolve","g":"Admin contributions","d":"Asks the wallet now, without waiting for the job.","a":"FINANCE or ADMIN","b":{"id":"{{id}}"},"q":[],"f":[]},{"m":"GET","p":"/api/v1/admin/contributions/stuck","g":"Admin contributions","d":"","a":"FINANCE or ADMIN","b":null,"q":[],"f":[]},{"m":"GET","p":"/api/v1/campaign-files/{docId}","g":"Campaign files","d":"","a":"public","b":null,"q":[["exp",false,""],["sig",false,""]],"f":[]},{"m":"GET","p":"/api/v1/campaigns","g":"Campaigns","d":"The public list.","a":"signed in","b":null,"q":[["page",true,"0"],["q",true,""],["type",true,""],["country",true,""],["category",true,""],["status",true,""],["sort",true,"newest"]],"f":[]},{"m":"POST","p":"/api/v1/campaigns","g":"Campaigns","d":"","a":"signed in","b":{"type":"string","title":"Example","story":"Hello from Postman","country":"KE","creditor":"string","milestones":[{"title":"Example","amount":1000}],"media":["string"],"category":"string","deadline":"2026-12-31T12:00:00Z"},"q":[],"f":[]},{"m":"GET","p":"/api/v1/campaigns/backed","g":"Campaigns","d":"What the signed-in person has put into campaigns, newest first, with where each campaign stands now.","a":"signed in","b":null,"q":[],"f":[]},{"m":"POST","p":"/api/v1/campaigns/drafts","g":"Campaigns","d":"","a":"signed in","b":{"type":"string","title":"Example","story":"Hello from Postman","country":"KE","creditor":"string","milestones":[{"title":"Example","amount":1000}],"media":["string"],"category":"string","days":1},"q":[],"f":[]},{"m":"GET","p":"/api/v1/campaigns/mine","g":"Campaigns","d":"Everything the signed-in person has started, drafts included, the one touched most recently first.","a":"signed in","b":null,"q":[],"f":[]},{"m":"DELETE","p":"/api/v1/campaigns/{id}","g":"Campaigns","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"GET","p":"/api/v1/campaigns/{id}","g":"Campaigns","d":"One campaign, with who started it, its sponsors and how long is left.","a":"signed in","b":null,"q":[],"f":[]},{"m":"POST","p":"/api/v1/campaigns/{id}/contributions","g":"Campaigns","d":"","a":"signed in","b":{"amount":1000,"anonymous":false},"q":[],"f":[]},{"m":"GET","p":"/api/v1/campaigns/{id}/documents","g":"Campaigns","d":"The owner sees every document and where it stands.","a":"signed in","b":null,"q":[],"f":[]},{"m":"POST","p":"/api/v1/campaigns/{id}/documents","g":"Campaigns","d":"","a":"signed in","b":null,"q":[["title",false,""],["kind",true,"OTHER"],["shared",true,"false"]],"f":[]},{"m":"DELETE","p":"/api/v1/campaigns/{id}/documents/{docId}","g":"Campaigns","d":"","a":"signed in","b":null,"q":[],"f":[]},{"m":"GET","p":"/api/v1/campaigns/{id}/documents/{docId}/link","g":"Campaigns","d":"A link that opens the file for five minutes.","a":"signed in","b":null,"q":[],"f":[]},{"m":"PUT","p":"/api/v1/campaigns/{id}/documents/{docId}/shared","g":"Campaigns","d":"","a":"signed in","b":{"shared":false},"q":[],"f":[]},{"m":"PUT","p":"/api/v1/campaigns/{id}/draft","g":"Campaigns","d":"","a":"signed in","b":{"type":"string","title":"Example","story":"Hello from Postman","country":"KE","creditor":"string","milestones":[{"title":"Example","amount":1000}],"media":["string"],"category":"string","days":1},"q":[],"f":[]},{"m":"POST","p":"/api/v1/campaigns/{id}/milestones/{index}/evidence","g":"Campaigns","d":"","a":"signed in","b":{"evidence":"string"},"q":[],"f":[]},{"m":"POST","p":"/api/v1/campaigns/{id}/submit","g":"Campaigns","d":"Checks the draft in full, then sends it for review.","a":"signed in","b":null,"q":[],"f":[]},{"m":"GET","p":"/health","g":"Health","d":"","a":"public","b":null,"q":[],"f":[]},{"m":"GET","p":"/api/v1/privacy/export","g":"Privacy","d":"","a":"signed in","b":null,"q":[],"f":[]}];
const keys = new Map();
function campaignCard(c, mode) {
  const pct = c.target ? Math.min(100, c.raised / c.target * 100) : 0;
  const bar = h('div', {class: 'bar'}, h('i', {}));
  bar.firstChild.style.width = pct + '%';
  const act = async (path, body) => { await api('funding', 'POST', path, body); refresh(); };
  const base = `/api/v1/admin/campaigns/${c.id}`;
  return h('div', {class: 'card'},
    h('h3', {}, c.title), h('span', {class: 'pill'}, c.type), ' ', h('span', {class: 'pill'}, c.status), bar,
    h('div', {class: 'muted'}, `${usd(c.raised)} of ${usd(c.target)}  |  ID ${c.id}`), h('p', {class: 'text'}, c.story),
    (c.milestones || []).map((m, i) => h('div', {class: 'row'},
      h('span', {}, `${i + 1}. ${m.title}  ${usd(m.amount)}`), h('span', {class: 'pill'}, m.status),
      m.evidence ? h('span', {class: 'muted text'}, m.evidence) : null,
      mode === 'mine' && c.status === 'FUNDED' && m.status === 'LOCKED' ? btn('Submit proof', async () => {
        const slot = h('div', {}, form('Proof for: ' + m.title, [{name: 'evidence', label: 'What was done, with links to photos or receipts', type: 'textarea'}], 'Send',
          v => act(`/api/v1/campaigns/${c.id}/milestones/${i}/evidence`, v)));
        document.getElementById('main').append(slot); slot.scrollIntoView();
      }, 'alt') : null,
      mode === 'admin' && ['IN_REVIEW', 'RELEASING'].includes(m.status) ? btn('Release', () => act(`${base}/milestones/${i}/release`, {})) : null)),
    mode === 'browse' && c.status === 'LIVE' && c.ownerId !== store.user.id ? form('Sponsor this campaign', [{name: 'amount', label: 'Amount in USD', type: 'number'}], 'Sponsor', async v => {
      const amount = cents(v.amount), slot = `${c.id}:${amount}`;
      if (!keys.has(slot)) keys.set(slot, uid());
      await api('funding', 'POST', `/api/v1/campaigns/${c.id}/contributions`, {amount}, {'Idempotency-Key': keys.get(slot)});
      keys.delete(slot); toast('Held in escrow. Thank you.'); refresh();
    }) : null,
    mode === 'admin' && c.status === 'UNDER_REVIEW' ? h('div', {class: 'row'}, btn('Approve', () => act(`${base}/decision`, {approve: true})), btn('Reject', () => act(`${base}/decision`, {approve: false}), 'red')) : null,
    mode === 'admin' && ['LIVE', 'FUNDED', 'REFUNDING'].includes(c.status) ? h('div', {class: 'row'}, btn('Refund sponsors', () => act(`${base}/refund`, {}), 'red')) : null);
}
const queue = (title, status) => ({title, admin: true, roles: status === 'UNDER_REVIEW' ? ['COMPLIANCE'] : ['FINANCE'], sub: `Campaigns with status ${status}.`, render: async () => {
  const rows = await api('funding', 'GET', `/api/v1/admin/campaigns?status=${status}`);
  return rows.length ? rows.map(c => campaignCard(c, 'admin')) : empty('Nothing here.');
}});
/* Funding as the app has it: campaign cards with a picture and progress, filters, a detail view with backing, and drafts. */
const CATEGORIES = {EDUCATION: 'Education', HEALTH: 'Health', BUSINESS: 'Business', COMMUNITY: 'Community', EMERGENCY: 'Emergency', FAMILY: 'Family', OTHER: 'Other'};
const SORTS = {newest: 'Newest', ending: 'Ending soon', raised: 'Most raised'};
const DEADLINES = {'30': '30 days', '60': '60 days', '90': '90 days', '180': '180 days', '365': '1 year', '': 'No deadline'};
const DOC_KINDS = {BUSINESS: 'Business registration', CERTIFICATE: 'Certificate', FINANCIAL: 'Financial statement', LETTER: 'Letter', QUOTE: 'Quote or invoice', PROPERTY: 'Property', OTHER: 'Other'};
const STATUS_TEXT = {DRAFT: 'Draft', UNDER_REVIEW: 'In review', LIVE: 'Live', FUNDED: 'Funded', COMPLETED: 'Completed', REFUNDING: 'Refunding', REJECTED: 'Not approved', REFUNDED: 'Refunded'};
const fundKeys = new Map();
const mediaId = id => url('social', '/media/' + id);
const percent = c => c.target ? Math.min(100, Math.floor(c.raised / c.target * 100)) : 0;
const daysLeft = c => c.deadline ? Math.ceil((new Date(c.deadline) - Date.now()) / 86400000) : null;
const shortUsd = v => { const n = Number(v || 0) / 100; return 'USD ' + (n >= 1e6 ? (n / 1e6).toFixed(1) + 'M' : n >= 1e4 ? Math.round(n / 1e3) + 'K' : n.toLocaleString('en-US', {maximumFractionDigits: 0})); };

function campaignCover(c, aspect = '16 / 10') {
  const media = c.media || [];
  const box = h('div', {class: 'ccover', style: `aspect-ratio:${aspect}`});
  if (media.length) box.append(h('img', {src: mediaId(media[0]), alt: '', loading: 'lazy', onerror: ev => ev.target.remove()}));
  box.append(h('span', {class: 'ctag'}, c.type === 'DEBT' ? 'Debt clearance' : (CATEGORIES[c.category] || 'Project')));
  return box;
}
function progressBar(c) {
  const bar = h('div', {class: 'bar'}, h('i', {}));
  bar.firstChild.style.width = percent(c) + '%';
  return bar;
}
function campaignTile(c, onOpen, extra) {
  const left = daysLeft(c);
  return h('div', {class: 'ctile', role: 'button', tabindex: '0', onclick: () => onOpen(c), onkeydown: ev => { if (ev.key === 'Enter') onOpen(c); }},
    campaignCover(c),
    h('div', {class: 'cbody'}, h('h3', {}, c.title),
      h('div', {class: 'muted'}, [c.ownerName, STATUS_TEXT[c.status] && c.status !== 'LIVE' ? STATUS_TEXT[c.status] : null].filter(Boolean).join('  ')),
      progressBar(c),
      h('div', {class: 'cnums'}, h('b', {}, shortUsd(c.raised)), h('span', {class: 'muted'}, ` of ${shortUsd(c.target)}  ${percent(c)}%`),
        left != null ? h('span', {class: 'muted right'}, left > 0 ? `${left} days left` : 'Ended') : null),
      extra));
}

/** One campaign in full, with the way to back it and, for its owner, the way to send proof. */
async function openCampaign(id, after = () => {}) {
  const ctl = openSheet('Campaign', {wide: true, onClose: after});
  const draw = async () => {
    const d = await api('funding', 'GET', `/api/v1/campaigns/${id}`);
    const c = d.campaign, owner = d.owner, ended = d.ended;
    const gallery = h('div', {class: 'cgallery'}, (c.media || []).length ? [h('img', {class: 'cmain', src: mediaId(c.media[0]), alt: ''}),
      c.media.length > 1 ? h('div', {class: 'cthumbs'}, c.media.map(m => h('img', {src: mediaId(m), alt: '', onclick: ev => { gallery.querySelector('.cmain').src = ev.target.src; }}))) : null] : campaignCover(c, '16 / 7'));
    const canBack = c.status === 'LIVE' && !owner && !ended;
    const amount = h('input', {type: 'number', min: '1', step: '1', placeholder: 'Amount in USD'});
    const anon = h('input', {type: 'checkbox', id: 'anonbox'});
    const chips = h('div', {class: 'row'}, [5, 10, 25, 50, 100].map(v => h('button', {class: 'chip', type: 'button', onclick: () => { amount.value = v; }}, 'USD ' + v)));
    const back = canBack ? h('div', {class: 'card'}, h('h3', {}, 'Back this campaign'), chips, h('div', {class: 'row'}, amount),
      h('label', {class: 'row'}, anon, h('span', {}, 'Hide my name. You will show as Anonymous in the supporters list.')),
      h('div', {class: 'row'}, btn('Back this campaign', async () => {
        const value = cents(amount.value);
        if (value < 100) throw new Error('The least you can give is USD 1');
        const slot = `${c.id}:${value}`;
        if (!fundKeys.has(slot)) fundKeys.set(slot, uid());
        await api('funding', 'POST', `/api/v1/campaigns/${c.id}/contributions`, {amount: value, anonymous: anon.checked}, {'Idempotency-Key': fundKeys.get(slot)});
        fundKeys.delete(slot); toast('Held in escrow. Thank you.'); await draw();
      }))) : null;
    const milestones = (c.milestones || []).map((m, i) => h('div', {class: 'cmile'},
      h('div', {class: 'grow'}, h('b', {}, `${i + 1}. ${m.title}`), h('div', {class: 'muted'}, usd(m.amount)), m.evidence ? h('div', {class: 'muted text'}, m.evidence) : null),
      badge(m.status),
      owner && c.status === 'FUNDED' && m.status === 'LOCKED' ? btn('Submit proof', async () => {
        const v = await dialog('Proof for ' + m.title, {ok: 'Send', fields: [{name: 'evidence', label: 'What was done, with links to photos or receipts', type: 'textarea'}]});
        if (!v) return;
        await api('funding', 'POST', `/api/v1/campaigns/${c.id}/milestones/${i}/evidence`, v); toast('Sent for review'); await draw();
      }, 'alt tiny') : null));
    const docs = d.documents || [];
    const openDoc = async doc => { const r = await api('funding', 'GET', `/api/v1/campaigns/${c.id}/documents/${doc.id}/link`); window.open(r.url || r.link, '_blank', 'noopener'); };
    const papers = h('div', {}, h('h3', {class: 'sub'}, 'Documents'),
      docs.length ? h('div', {class: 'rows'}, docs.map(doc => item({title: doc.title || DOC_KINDS[doc.kind] || 'Document', badges: [badge(doc.status || 'VERIFIED')],
        sub: [DOC_KINDS[doc.kind], owner ? (doc.shared ? 'Shown to supporters' : 'Private') : 'Verified by our team'].filter(Boolean).join('  '),
        trailing: owner ? h('div', {class: 'acts'}, btn('Open', () => openDoc(doc), 'alt tiny'),
          btn(doc.shared ? 'Hide' : 'Show', async () => { await api('funding', 'PUT', `/api/v1/campaigns/${c.id}/documents/${doc.id}/shared`, {shared: !doc.shared}); await draw(); }, 'alt tiny'),
          btn('Delete', async () => { if (await sure('Delete document', 'It is removed from this campaign.', 'Delete')) { await api('funding', 'DELETE', `/api/v1/campaigns/${c.id}/documents/${doc.id}`); await draw(); } }, 'alt tiny')) : null})))
        : h('div', {class: 'muted'}, owner ? 'No documents yet. Verified papers make supporters trust a campaign.' : 'No verified documents are shown for this campaign.'),
      owner && ['UNDER_REVIEW', 'LIVE', 'FUNDED'].includes(c.status) ? h('div', {class: 'row'}, btn('Add a document', async () => {
        const f = await pickFile('.pdf,image/*'); if (!f) return;
        const v = await dialog('Add a document', {ok: 'Upload', fields: [{name: 'title', label: 'Title', value: f.name.replace(/\.[^.]+$/, '')}, {name: 'kind', label: 'What is it', options: Object.values(DOC_KINDS)}, {name: 'shared', label: 'Show it to supporters once verified', options: ['No', 'Yes']}]});
        if (!v) return;
        const kind = Object.entries(DOC_KINDS).find(([, t]) => t === v.kind)[0];
        await attempt(async () => {
          await freshToken();
          const r = await fetch(url('funding', `/api/v1/campaigns/${c.id}/documents?title=${encodeURIComponent(v.title)}&kind=${kind}&shared=${v.shared === 'Yes'}`), {method: 'POST', headers: {Authorization: 'Bearer ' + store.token, 'Content-Type': f.type || 'application/octet-stream'}, body: f});
          if (!r.ok) throw new Error((await r.json().catch(() => ({}))).message || 'Could not upload the file');
        });
        await draw();
      }, 'alt')) : null);
    const supporters = h('div', {}, h('h3', {class: 'sub'}, `Supporters (${d.contributions || 0})`),
      (d.sponsors || []).length ? h('div', {class: 'rows'}, d.sponsors.map(s => item({title: s.name + (s.mine ? ' (you)' : ''), sub: stamp(s.createdAt), trailing: h('b', {}, usd(s.amount))})))
        : h('div', {class: 'muted'}, 'No one has backed this campaign yet.'));
    const left = daysLeft(c);
    put(ctl.body, gallery,
      h('div', {class: 'cdetail'}, h('div', {class: 'cleft'},
        h('div', {}, badge(STATUS_TEXT[c.status] || c.status), ' ', badge(c.type === 'DEBT' ? 'Debt clearance' : (CATEGORIES[c.category] || 'Project'))),
        h('h2', {}, c.title), h('div', {class: 'muted'}, `By ${c.ownerName || 'the organiser'}${c.country ? '  ' + c.country : ''}`),
        h('p', {class: 'text'}, c.story),
        c.type === 'DEBT' && c.creditor && owner ? h('div', {class: 'muted'}, 'Creditor: ' + c.creditor) : null,
        h('h3', {class: 'sub'}, 'Milestones'), ...milestones, papers, supporters),
        h('div', {class: 'cright'}, h('div', {class: 'card'}, h('div', {class: 'big'}, usd(c.raised)), h('div', {class: 'muted'}, `raised of ${shortUsd(c.target)} goal`), progressBar(c),
          h('div', {class: 'muted'}, `${percent(c)}% funded${left != null ? (left > 0 ? `, ${left} days left` : ', ended') : ''}`)), back,
          owner && c.status === 'LIVE' ? h('div', {class: 'muted'}, 'Share this campaign by sending its link from the app.') : null)));
  };
  try { await draw(); } catch (e) { ctl.close(); throw e; }
}

/** The list of campaigns, as cards, with search, category, type and sort. */
function campaignsPage(view) {
  const st = {q: '', category: '', type: '', sort: 'newest', page: 0};
  const grid = h('div', {class: 'cgrid'}), more = h('div', {class: 'row center'});
  const pills = h('div', {class: 'cats'});
  async function load(append) {
    if (!append) st.page = 0;
    let path = '/api/v1/campaigns/mine';
    if (view === 'backed') path = '/api/v1/campaigns/backed';
    else if (view === 'browse') {
      const q = new URLSearchParams();
      if (st.q) q.set('q', st.q); if (st.type) q.set('type', st.type); if (st.category) q.set('category', st.category);
      q.set('sort', st.sort); if (st.page) q.set('page', st.page);
      path = '/api/v1/campaigns?' + q;
    }
    let rows = await api('funding', 'GET', path);
    if (view === 'backed') rows = rows.filter(r => r.campaign).map(r => ({...r.campaign, mine: r.amount}));
    const drafts = view === 'mine' ? rows.filter(r => r.status === 'DRAFT') : [];
    if (view === 'mine') rows = rows.filter(r => r.status !== 'DRAFT');
    const open = c => attempt(() => c.status === 'DRAFT' ? startCampaign(c, () => load()) : openCampaign(c.id, () => load()));
    const tiles = [
      ...drafts.map(c => campaignTile(c, open, h('div', {class: 'row'}, btn('Continue', () => startCampaign(c, () => load()), 'alt tiny'),
        btn('Delete', async ev => { if (await sure('Delete this draft?', 'It cannot be brought back.', 'Delete')) { await api('funding', 'DELETE', `/api/v1/campaigns/${c.id}`); await load(); } }, 'alt tiny')))),
      ...rows.map(c => campaignTile(c, open, view === 'backed' && c.mine ? h('div', {class: 'muted'}, 'You gave ' + usd(c.mine)) : null))];
    if (append) grid.append(...tiles); else put(grid, tiles.length ? tiles : h('div', {class: 'wide'}, empty(view === 'mine' ? 'You have not started a campaign.' : view === 'backed' ? 'You have not backed a campaign yet.' : 'No campaigns match.')));
    put(more, view === 'browse' && rows.length >= 20 ? btn('Show more', async () => { st.page++; await load(true); }, 'alt') : null);
  }
  const drawPills = () => put(pills, [['', 'All'], ...Object.entries(CATEGORIES)].map(([k, t]) => h('button', {class: 'cpill' + (st.category === k ? ' on' : ''), type: 'button',
    onclick: () => { st.category = st.category === k ? '' : k; drawPills(); attempt(load); }}, t)));
  const controls = view === 'browse' ? [h('h2', {class: 'chero'}, 'Back people and projects you believe in'), h('div', {class: 'muted'}, 'Every contribution is held in escrow and released as milestones are proven.'),
    searchBox('Search campaigns by title', v => { st.q = v; load(); }), pills,
    h('div', {class: 'row'}, filterPill('Type', {'': 'All types', PROJECT: 'Projects', DEBT: 'Debts'}, st.type, v => { st.type = v; load(); }),
      filterPill('Sort', SORTS, st.sort, v => { st.sort = v; load(); }))] : [];
  drawPills();
  return load().then(() => [...controls, grid, more]);
}

/** Start or continue a campaign: what it is, the story, milestones, pictures and when it ends. Save a draft or send it for review. */
async function startCampaign(draft, after = () => {}) {
  const ctl = openSheet(draft ? 'Continue your draft' : 'Start a campaign', {wide: true, onClose: after});
  const d = draft || {};
  const f = {id: d.id || null, type: d.type || 'PROJECT', category: d.category || '', title: d.title || '', story: d.story || '', country: d.country || store.user.country || 'KE',
    creditor: d.creditor || '', media: [...(d.media || [])], days: d.draftDays ?? (d.deadline ? Math.max(1, Math.round((new Date(d.deadline) - Date.now()) / 86400000)) : 30),
    milestones: (d.milestones || []).length ? d.milestones.map(m => ({title: m.title, amount: (m.amount / 100).toString()})) : [{title: '', amount: ''}]};
  const pics = h('div', {class: 'cthumbs'}), rowsBox = h('div', {class: 'rows'});
  const bind = (key, tag = 'input', attrs = {}) => { const el = h(tag, {...attrs, value: f[key]}); el.value = f[key]; el.addEventListener('input', () => { f[key] = el.value; }); return el; };
  const select = (key, opts) => { const el = h('select', {}, Object.entries(opts).map(([k, t]) => h('option', {value: k}, t))); el.value = String(f[key]); el.addEventListener('change', () => { f[key] = el.value; if (key === 'type') drawType(); }); return el; };
  const typeBox = h('div', {});
  const drawType = () => put(typeBox, f.type === 'DEBT' ? h('label', {}, 'Creditor', bind('creditor')) : null);
  const drawPics = () => put(pics, [...f.media.map((id, i) => h('div', {class: 'cpic'}, h('img', {src: mediaId(id), alt: ''}), h('button', {class: 'link', type: 'button', onclick: () => { f.media.splice(i, 1); drawPics(); }}, 'Remove'))),
    f.media.length < 6 ? btn('Add a picture', async () => { const file = await pickFile('image/*'); if (!file) return; const up = await uploadMedia(file); f.media.push(up.id); drawPics(); }, 'alt tiny') : null]);
  const drawRows = () => put(rowsBox, f.milestones.map((m, i) => {
    const t = h('input', {placeholder: 'What will be done', value: m.title}), a = h('input', {type: 'number', min: '1', placeholder: 'USD', value: m.amount, style: 'max-width:9rem'});
    t.addEventListener('input', () => { m.title = t.value; }); a.addEventListener('input', () => { m.amount = a.value; });
    return h('div', {class: 'row'}, h('span', {class: 'muted'}, i + 1 + '.'), t, a, f.milestones.length > 1 ? btn('Remove', () => { f.milestones.splice(i, 1); drawRows(); }, 'alt tiny') : null);
  }));
  const body = () => ({type: f.type, title: f.title.trim(), story: f.story.trim(), country: f.country.trim().toUpperCase(), creditor: f.type === 'DEBT' ? f.creditor.trim() || null : null,
    category: f.category || 'OTHER', media: f.media, days: f.days === '' ? null : Number(f.days),
    milestones: f.milestones.filter(m => m.title.trim() || m.amount).map(m => ({title: m.title.trim(), amount: cents(m.amount)}))});
  const save = async () => {
    const b = body();
    const r = f.id ? await api('funding', 'PUT', `/api/v1/campaigns/${f.id}/draft`, b) : await api('funding', 'POST', '/api/v1/campaigns/drafts', b);
    f.id = r.id; return r;
  };
  drawType(); drawPics(); drawRows();
  ctl.body.append(
    h('div', {class: 'form'}, h('label', {}, 'What is it for', select('type', {PROJECT: 'A project', DEBT: 'Clearing a debt'})),
      h('label', {}, 'Category', select('category', {'': 'Choose one', ...CATEGORIES})), typeBox,
      h('label', {}, 'Title', bind('title', 'input', {maxlength: 140})), h('label', {}, 'Country code', bind('country')),
      h('label', {}, 'Your story', bind('story', 'textarea', {rows: 7, maxlength: 10000})),
      h('label', {}, 'Pictures'), pics,
      h('label', {}, 'Milestones. Money is released one at a time, as you prove each one.'), rowsBox,
      btn('Add a milestone', () => { if (f.milestones.length < 12) { f.milestones.push({title: '', amount: ''}); drawRows(); } }, 'alt tiny'),
      h('label', {}, 'How long it runs', select('days', DEADLINES)),
      h('div', {class: 'row'}, btn('Save draft', async () => { await save(); toast('Draft saved'); ctl.close(); }, 'alt'),
        btn('Send for review', async () => {
          const b = body();
          if (!b.title || !b.story) throw new Error('Add a title and your story first');
          if (!b.milestones.length || b.milestones.some(m => !m.title || m.amount < 100)) throw new Error('Each milestone needs a name and at least USD 1');
          await save(); await api('funding', 'POST', `/api/v1/campaigns/${f.id}/submit`, {});
          toast('Sent for review'); ctl.close();
        }))));
}

let page = 0;
boot('funding', [
  {title: 'Browse', sub: 'Live, funded and completed campaigns.', render: () => campaignsPage('browse')},
  {title: 'Start a campaign', sub: 'You need a verified identity. A person on our team reviews it before it goes live.', render: () => h('div', {class: 'card'}, h('h3', {}, 'Raise money for a project or clear a debt'), h('p', {class: 'text muted'}, 'Tell your story, set milestones and add pictures. Save a draft and come back, or send it for review. Supporters\' money is held in escrow and released as you prove each milestone.'), h('div', {class: 'row'}, btn('Start a campaign', () => startCampaign(null, () => show(2)))))},
  {title: 'My campaigns', sub: 'Drafts and the campaigns you have started. Send proof for each milestone, in order, once funded.', render: () => campaignsPage('mine')},
  queue('Under review', 'UNDER_REVIEW'), queue('Live', 'LIVE'), queue('Funded / milestones', 'FUNDED'), queue('Refunding', 'REFUNDING'),
  {title: 'Backed by me', sub: 'Campaigns you contributed to.', render: () => campaignsPage('backed')},
  explorerTab('funding', ENDPOINTS),
]);
