const keys = new Map();
function campaignCard(c, mode) {
  const pct = c.target ? Math.min(100, c.raised / c.target * 100) : 0;
  const bar = h('div', {class: 'bar'}, h('i', {}));
  bar.firstChild.style.width = pct + '%';
  const act = async (path, body) => { await api('funding', 'POST', path, body); refresh(); };
  const base = `/api/v1/admin/campaigns/${c.id}`;
  return h('div', {class: 'card'},
    h('h3', {}, c.title), h('span', {class: 'pill'}, c.type), ' ', h('span', {class: 'pill'}, c.status), bar,
    h('div', {class: 'muted'}, `${kes(c.raised)} of ${kes(c.target)}  |  ID ${c.id}`), h('p', {class: 'text'}, c.story),
    (c.milestones || []).map((m, i) => h('div', {class: 'row'},
      h('span', {}, `${i + 1}. ${m.title}  ${kes(m.amount)}`), h('span', {class: 'pill'}, m.status),
      m.evidence ? h('span', {class: 'muted text'}, m.evidence) : null,
      mode === 'mine' && c.status === 'FUNDED' && m.status === 'LOCKED' ? btn('Submit proof', async () => {
        const slot = h('div', {}, form('Proof for: ' + m.title, [{name: 'evidence', label: 'What was done, with links to photos or receipts', type: 'textarea'}], 'Send',
          v => act(`/api/v1/campaigns/${c.id}/milestones/${i}/evidence`, v)));
        document.getElementById('main').append(slot); slot.scrollIntoView();
      }, 'alt') : null,
      mode === 'admin' && ['IN_REVIEW', 'RELEASING'].includes(m.status) ? btn('Release', () => act(`${base}/milestones/${i}/release`, {})) : null)),
    mode === 'browse' && c.status === 'LIVE' && c.ownerId !== store.user.id ? form('Sponsor this campaign', [{name: 'amount', label: 'Amount in KES', type: 'number'}], 'Sponsor', async v => {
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
let page = 0;
boot('funding', [
  {title: 'Browse', sub: 'Live, funded and completed campaigns.', render: async () => {
    const rows = await api('funding', 'GET', `/api/v1/campaigns?page=${page}`);
    return [...(rows.length ? rows.map(c => campaignCard(c, 'browse')) : [empty('No campaigns on this page.')]),
      h('div', {class: 'row'}, page > 0 ? btn('Newer', () => { page--; refresh(); }, 'alt') : null, rows.length === 20 ? btn('Older', () => { page++; refresh(); }, 'alt') : null)];
  }},
  {title: 'Start a campaign', sub: 'You need a verified identity. An admin reviews it before it goes live.', render: () =>
    form('New campaign', [{name: 'type', label: 'Type', options: ['PROJECT', 'DEBT']}, {name: 'title', label: 'Title'}, {name: 'country', label: 'Country code', value: store.user.country || 'KE'},
      {name: 'creditor', label: 'Creditor (debt campaigns only)'}, {name: 'milestones', label: 'Milestones in KES, one per line as Title:Amount', type: 'textarea', value: 'Materials:40000\nPrototype:25000'}, {name: 'story', label: 'Your story', type: 'textarea'}], 'Submit for review', async v => {
      const milestones = v.milestones.split('\n').filter(l => l.includes(':')).map(l => ({title: l.slice(0, l.lastIndexOf(':')).trim(), amount: cents(l.slice(l.lastIndexOf(':') + 1))}));
      await api('funding', 'POST', '/api/v1/campaigns', {...v, creditor: v.creditor || null, milestones}); toast('Submitted for review'); show(2);
    })},
  {title: 'My campaigns', sub: 'Submit proof for each milestone, in order, once fully funded.', render: async () => {
    const rows = await api('funding', 'GET', '/api/v1/campaigns/mine');
    return rows.length ? rows.map(c => campaignCard(c, 'mine')) : empty('You have no campaigns yet.');
  }},
  queue('Under review', 'UNDER_REVIEW'), queue('Live', 'LIVE'), queue('Funded / milestones', 'FUNDED'), queue('Refunding', 'REFUNDING'),
]);
