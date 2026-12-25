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
let page = 0;
boot('funding', [
  {title: 'Browse', sub: 'Live, funded and completed campaigns.', render: async () => {
    const rows = await api('funding', 'GET', `/api/v1/campaigns?page=${page}`);
    return [...(rows.length ? rows.map(c => campaignCard(c, 'browse')) : [empty('No campaigns on this page.')]),
      h('div', {class: 'row'}, page > 0 ? btn('Newer', () => { page--; refresh(); }, 'alt') : null, rows.length === 20 ? btn('Older', () => { page++; refresh(); }, 'alt') : null)];
  }},
  {title: 'Start a campaign', sub: 'You need a verified identity. An admin reviews it before it goes live.', render: () =>
    form('New campaign', [{name: 'type', label: 'Type', options: ['PROJECT', 'DEBT']}, {name: 'title', label: 'Title'}, {name: 'country', label: 'Country code', value: store.user.country || 'KE'},
      {name: 'creditor', label: 'Creditor (debt campaigns only)'}, {name: 'milestones', label: 'Milestones in USD, one per line as Title:Amount', type: 'textarea', value: 'Materials:40000\nPrototype:25000'}, {name: 'story', label: 'Your story', type: 'textarea'}], 'Submit for review', async v => {
      const milestones = v.milestones.split('\n').filter(l => l.includes(':')).map(l => ({title: l.slice(0, l.lastIndexOf(':')).trim(), amount: cents(l.slice(l.lastIndexOf(':') + 1))}));
      await api('funding', 'POST', '/api/v1/campaigns', {...v, creditor: v.creditor || null, milestones}); toast('Submitted for review'); show(2);
    })},
  {title: 'My campaigns', sub: 'Submit proof for each milestone, in order, once fully funded.', render: async () => {
    const rows = await api('funding', 'GET', '/api/v1/campaigns/mine');
    return rows.length ? rows.map(c => campaignCard(c, 'mine')) : empty('You have no campaigns yet.');
  }},
  queue('Under review', 'UNDER_REVIEW'), queue('Live', 'LIVE'), queue('Funded / milestones', 'FUNDED'), queue('Refunding', 'REFUNDING'),
  {title: 'Backed by me', sub: 'Campaigns you contributed to.', render: async () => {
    const rows = await api('funding', 'GET', '/api/v1/campaigns/backed');
    return rows.length ? rows.map(c => campaignCard(c, 'browse')) : empty('You have not backed a campaign yet.');
  }},
  explorerTab('funding', ENDPOINTS),
]);
