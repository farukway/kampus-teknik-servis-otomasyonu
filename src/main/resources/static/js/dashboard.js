(() => {
  "use strict";
  const $ = (id) => document.getElementById(id);
  const S = { tickets: [], parts: [], techs: [], filter: "ALL", url: location.origin, newLogs: 0, drawerOpen: false, busy: false, again: false };

  const esc = (v) => String(v == null ? "" : v).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");
  const hhmmss = (iso) => (iso && iso.split("T")[1]) ? iso.split("T")[1].substring(0, 8) : "";

  function toast(msg, type) {
    const el = document.createElement("div");
    el.className = "toast " + (type || "success");
    el.textContent = msg;
    $("toastHost").appendChild(el);
    setTimeout(() => { el.classList.add("out"); setTimeout(() => el.remove(), 320); }, 3500);
  }
  async function api(url, opts) {
    const res = await fetch(url, opts);
    let data = {};
    try { data = await res.json(); } catch (e) { /* boş gövde */ }
    if (!res.ok) throw new Error(data.error || ("İstek başarısız (" + res.status + ")"));
    return data;
  }
  const post = (url, body) => api(url, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body || {}) });

  /* ---------- üst bar ---------- */
  async function loadInfo() {
    try {
      const i = await api("/api/info");
      S.url = i.mobileUrl;
      $("mobileUrl").textContent = i.mobileUrl; $("mobileUrl").href = i.mobileUrl;
      $("qrUrl").textContent = i.mobileUrl;
    } catch (e) { toast("Sunucu bilgisi alınamadı", "error"); }
  }
  $("copyBtn").addEventListener("click", async () => {
    try { await navigator.clipboard.writeText(S.url); toast("Adres kopyalandı: " + S.url); }
    catch (e) {
      const ta = document.createElement("textarea"); ta.value = S.url; document.body.appendChild(ta); ta.select();
      try { document.execCommand("copy"); toast("Adres kopyalandı: " + S.url); } catch (e2) { toast("Adres: " + S.url, "warning"); }
      ta.remove();
    }
  });
  $("qrBtn").addEventListener("click", () => $("qrModal").classList.remove("hidden"));
  $("qrClose").addEventListener("click", () => $("qrModal").classList.add("hidden"));
  $("qrModal").addEventListener("click", (e) => { if (e.target === $("qrModal")) $("qrModal").classList.add("hidden"); });

  /* ---------- veri yükleme ---------- */
  async function loadTickets() {
    if (S.busy) { S.again = true; return; }
    S.busy = true;
    try {
      const d = await api("/api/tickets");
      S.tickets = d.tickets || []; S.parts = d.parts || []; S.techs = d.technicians || [];
      renderKpis(d.stats || {}); renderTickets(); renderStock(); renderTechs();
    } catch (e) { toast("Veriler yüklenemedi: " + e.message, "error"); }
    finally { S.busy = false; if (S.again) { S.again = false; loadTickets(); } }
  }

  function renderKpis(st) {
    $("kOpen").textContent = st.open || 0;
    const risky = S.tickets.filter((t) => t.status !== "RESOLVED" && (t.urgentBadge || isBreached(t))).length;
    $("kUrgent").textContent = risky;
    const rated = S.techs.filter((t) => t.ratingCount > 0);
    const n = rated.reduce((a, t) => a + t.ratingCount, 0);
    $("kRating").textContent = n ? ((rated.reduce((a, t) => a + t.averageRating * t.ratingCount, 0) / n).toFixed(2) + " ★") : "–";
    $("kStock").textContent = S.parts.filter((p) => p.stockQuantity <= 2).length;
  }

  /* ---------- talep kartları ---------- */
  const isBreached = (t) => t.status !== "RESOLVED" && (t.slaBreached || (t.slaDeadline && new Date(t.slaDeadline).getTime() <= Date.now()));

  function stripe(t) {
    if (t.status === "RESOLVED") return "green";
    if (t.urgentBadge || isBreached(t) || t.chronicAssetBonus) return "red";
    if (t.approvalStatus === "PENDING_APPROVAL") return "yellow";
    return "blue";
  }
  function slaText(t) {
    if (t.status === "RESOLVED") return ["SLA kapandı", "ok"];
    if (isBreached(t)) return ["SLA SÜRESİ AŞILDI", "bad"];
    const s = Math.max(0, Math.floor((new Date(t.slaDeadline).getTime() - Date.now()) / 1000));
    return ["SLA " + String(Math.floor(s / 60)).padStart(2, "0") + ":" + String(s % 60).padStart(2, "0"), s <= 300 ? "warn" : ""];
  }

  function renderTickets() {
    const host = $("tickets");
    const keep = {};
    host.querySelectorAll("select[data-part]").forEach((s) => { if (s.value) keep[s.dataset.part] = s.value; });

    const list = S.tickets.filter((t) => {
      if (S.filter === "ACTIVE") return t.status !== "RESOLVED";
      if (S.filter === "APPROVAL") return t.approvalStatus === "PENDING_APPROVAL";
      if (S.filter === "RESOLVED") return t.status === "RESOLVED";
      return true;
    });
    if (!list.length) { host.innerHTML = '<div class="empty">Bu filtrede talep yok.</div>'; return; }

    const opts = S.parts.map((p) => '<option value="' + p.id + '"' + (p.stockQuantity <= 0 ? " disabled" : "") + ">" +
      esc(p.partName) + " — " + Number(p.unitPrice).toFixed(0) + " TL (stok " + p.stockQuantity + ")</option>").join("");

    host.innerHTML = list.map((t) => {
      const done = t.status === "RESOLVED", pending = t.approvalStatus === "PENDING_APPROVAL", br = isBreached(t);
      const [sl, sc] = slaText(t);
      const canStart = t.status === "OPEN" || t.status === "ASSIGNED";
      const canUp = !done && t.assignedTechnicianRank !== "SeniorTech";
      return '<article class="t-card ' + stripe(t) + (br ? " breach" : "") + '" data-id="' + t.id + '">' +
        '<div class="t-top"><div class="row">' +
          '<span class="pill p-code">' + esc(t.ticketCode) + '</span>' +
          '<span class="pill p-class">' + esc(t.ticketClass) + '</span>' +
          (t.assetCode ? '<span class="pill p-asset">' + esc(t.assetCode) + '</span>' : "") +
          (t.chronicAssetBonus ? '<span class="pill p-dark-red">KRONİK +20</span>' : "") +
          (t.urgentBadge ? '<span class="pill p-red">ACİL / SLA</span>' : "") +
          (pending ? '<span class="pill p-yellow">Maliyet Onayı Bekliyor</span>' : "") +
        '</div><div class="row">' +
          '<span class="pill p-sla ' + sc + '" data-sla="' + esc(t.slaDeadline || "") + '" data-done="' + (done ? 1 : 0) + '" data-breach="' + (t.slaBreached ? 1 : 0) + '">' + sl + '</span>' +
          '<span class="pill p-prio' + (t.priorityScore >= 90 ? " hi" : "") + '">Öncelik ' + t.priorityScore + '</span>' +
        '</div></div>' +
        '<h3 class="t-title">' + esc(t.locationOrDevice) + '</h3>' +
        '<p class="t-desc">' + esc(t.description) + '</p>' +
        '<div class="t-info">' +
          '<span><span class="lbl">Talep eden:</span> <b>' + esc(t.requesterName) + '</b></span>' +
          '<span><span class="lbl">Zorluk:</span> <b>' + t.difficultyLevel + '/10</b></span>' +
          '<span><span class="lbl">Teknisyen:</span> <b>' + esc(t.assignedTechnicianName) + '</b> (' + esc(t.assignedTechnicianRank) + ')</span>' +
          '<span>' + esc(t.specificDetails) + '</span>' +
          (t.usedPartName ? '<span><span class="lbl">Parça:</span> <b>' + esc(t.usedPartName) + '</b> · ' + Number(t.partCost).toFixed(0) + ' TL · ' + esc(t.approvalStatusLabel) + '</span>' : "") +
        '</div>' +
        (!done ? '<div class="parts"><select data-part="' + t.id + '"><option value="">Yedek parça seç…</option>' + opts + '</select>' +
          '<button class="btn btn-part" data-act="part" data-id="' + t.id + '">Parça Kullan</button></div>' : "") +
        (t.rating ? '<div class="rated">Öğrenci puanı: ' + "★".repeat(t.rating) + "☆".repeat(5 - t.rating) + " (" + t.rating + "/5)" + (t.ratingComment ? " — “" + esc(t.ratingComment) + "”" : "") + '</div>' : "") +
        '<div class="t-foot"><span class="status s-' + t.status + '">' + esc(t.statusLabel) + '</span><div class="actions">' +
          (pending ? '<button class="btn btn-approve" data-act="approve" data-id="' + t.id + '">Maliyeti Onayla</button>' : "") +
          (canStart ? '<button class="btn btn-go" data-act="start" data-id="' + t.id + '">Onarıma Başla</button>' : "") +
          (!done ? '<button class="btn btn-ok" data-act="resolve" data-id="' + t.id + '">Tamamlandı Yap</button>' : "") +
          (canUp ? '<button class="btn btn-up" data-act="up" data-id="' + t.id + '">Senior\'a Yükselt</button>' : "") +
          (!done && !br ? '<button class="btn btn-ghost" data-act="sla" data-id="' + t.id + '">SLA Süresini Test Et</button>' : "") +
        '</div></div></article>';
    }).join("");

    host.querySelectorAll("select[data-part]").forEach((s) => { if (keep[s.dataset.part]) s.value = keep[s.dataset.part]; });
  }

  $("tickets").addEventListener("click", async (e) => {
    const b = e.target.closest("button[data-act]"); if (!b) return;
    const id = b.dataset.id, act = b.dataset.act;
    b.disabled = true;
    try {
      if (act === "start") { await api("/api/tickets/" + id + "/status", { method: "PATCH", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ status: "IN_PROGRESS" }) }); toast("Onarım başlatıldı."); }
      else if (act === "resolve") { await api("/api/tickets/" + id + "/status", { method: "PATCH", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ status: "RESOLVED" }) }); toast("Talep tamamlandı. Öğrenciye değerlendirme kartı gönderildi."); }
      else if (act === "up") { await post("/api/tickets/" + id + "/escalate"); toast("Talep SeniorTech'e yükseltildi."); }
      else if (act === "approve") { await post("/api/tickets/" + id + "/approve-part"); toast("Maliyet onaylandı, parça stoktan düşüldü."); }
      else if (act === "sla") { await post("/api/tickets/" + id + "/expire-sla"); toast("SLA süresi doldu (test).", "warning"); }
      else if (act === "part") {
        const sel = document.querySelector('select[data-part="' + id + '"]');
        if (!sel || !sel.value) { toast("Önce bir yedek parça seçin.", "warning"); b.disabled = false; return; }
        const r = await post("/api/tickets/" + id + "/parts", { partId: Number(sel.value) });
        if (r.ticket.approvalStatus === "PENDING_APPROVAL") toast("1.000 TL üstü parça: Senior maliyet onayı bekleniyor.", "warning");
        else toast("Parça onaylandı, stoktan 1 adet düşüldü.");
      }
      await Promise.all([loadTickets(), loadLogs()]);
    } catch (err) { toast(err.message, "error"); b.disabled = false; }
  });

  $("filters").addEventListener("click", (e) => {
    const b = e.target.closest("button[data-f]"); if (!b) return;
    S.filter = b.dataset.f;
    document.querySelectorAll("#filters button").forEach((x) => x.classList.toggle("on", x === b));
    renderTickets();
  });

  /* ---------- canlı SLA sayacı ---------- */
  setInterval(() => {
    document.querySelectorAll(".p-sla[data-sla]").forEach((el) => {
      if (el.dataset.done === "1" || !el.dataset.sla) return;
      const diff = Math.floor((new Date(el.dataset.sla).getTime() - Date.now()) / 1000);
      if (el.dataset.breach === "1" || diff <= 0) {
        el.textContent = "SLA SÜRESİ AŞILDI"; el.className = "pill p-sla bad";
        const c = el.closest(".t-card");
        if (c && !c.classList.contains("breach")) { c.classList.remove("blue", "yellow"); c.classList.add("red", "breach"); }
      } else {
        el.textContent = "SLA " + String(Math.floor(diff / 60)).padStart(2, "0") + ":" + String(diff % 60).padStart(2, "0");
        el.className = "pill p-sla" + (diff <= 300 ? " warn" : "");
      }
    });
  }, 1000);

  /* ---------- yan paneller ---------- */
  function renderStock() {
    $("stockList").innerHTML = S.parts.map((p) => {
      const cls = p.stockQuantity <= 0 ? " out" : p.stockQuantity <= 2 ? " low" : "";
      return '<div class="stock' + cls + '"><div><b>' + esc(p.partName) + '</b><small>' + Number(p.unitPrice).toFixed(0) + ' TL' + (p.requiresSeniorApproval ? " · Senior onayı" : "") + '</small></div><span class="qty">' + p.stockQuantity + '</span></div>';
    }).join("") || '<div class="empty">Parça yok</div>';
  }
  function renderTechs() {
    const maxLoad = Math.max(5, ...S.techs.map((t) => t.activeTicketCount));
    $("techList").innerHTML = S.techs.map((t) => {
      const senior = t.rankTitle === "SeniorTech";
      const w = (t.averageRating / 5 * 100).toFixed(0);
      return '<div class="tech"><div class="tech-top"><b>' + esc(t.fullName) + '</b><span class="rk ' + (senior ? "senior" : "junior") + '">' + esc(t.rankTitle) + '</span></div>' +
        '<div class="tech-stars"><span class="stars"><i style="--w:' + w + '%"></i></span>' +
        (t.ratingCount ? '<b>' + Number(t.averageRating).toFixed(2) + '</b> (' + t.ratingCount + ' oy)' : "Henüz puan yok") + '</div>' +
        '<div class="load"><span style="--w:' + (t.activeTicketCount / maxLoad * 100).toFixed(0) + '%"></span></div>' +
        '<small>Aktif iş: ' + t.activeTicketCount + ' · Zorluk limiti: ' + t.maxDifficultyLimit + '</small></div>';
    }).join("");
  }

  /* ---------- OOP konsol çekmecesi ---------- */
  function setDrawer(open) {
    S.drawerOpen = open;
    $("drawer").classList.toggle("open", open);
    $("drawer").setAttribute("aria-hidden", String(!open));
    if (open) { S.newLogs = 0; $("fabCount").classList.add("hidden"); }
  }
  $("drawerFab").addEventListener("click", () => setDrawer(!S.drawerOpen));
  $("drawerClose").addEventListener("click", () => setDrawer(false));
  document.addEventListener("keydown", (e) => { if (e.key === "Escape") { setDrawer(false); $("qrModal").classList.add("hidden"); } });

  async function loadLogs() {
    try {
      const d = await api("/api/logs");
      $("console").innerHTML = (d.logs || []).map((l) =>
        '<div class="log ' + esc(l.eventType) + '"><div class="log-meta"><b>[' + esc(l.sourceComponent) + ']</b><span>' + hhmmss(l.createdAt) + '</span></div>' +
        '<span class="code">' + esc(l.ticketCode || "SYS") + '</span>' + esc(l.message) + '</div>').join("");
    } catch (e) { /* sessiz */ }
  }

  /* ---------- SSE ---------- */
  function connect() {
    const es = new EventSource("/api/stream"), b = $("sseBadge");
    es.addEventListener("connected", () => { b.className = "live on"; b.lastElementChild.textContent = "Canlı"; });
    es.addEventListener("ticket_update", (ev) => {
      try {
        const p = JSON.parse(ev.data);
        if (p.eventType === "TICKET_CREATED") toast("Yeni talep: " + p.ticketCode + " (" + p.ticketClass + ")");
        else if (p.eventType === "TICKET_RATED") toast(p.message);
        else if (p.eventType === "SLA_BREACHED") toast(p.message, "error");
        else if (p.eventType === "COST_APPROVAL_REQUIRED") toast(p.message, "warning");
        else if (p.eventType === "CHRONIC_ASSET_ALERT") toast(p.message, "warning");
        if (!S.drawerOpen) { S.newLogs++; const f = $("fabCount"); f.textContent = S.newLogs; f.classList.remove("hidden"); }
      } catch (e) { /* geçersiz olay */ }
      loadTickets(); loadLogs();
    });
    es.onerror = () => { b.className = "live off"; b.lastElementChild.textContent = "Yeniden bağlanıyor"; };
  }

  loadInfo(); loadTickets(); loadLogs(); connect();
})();
