(() => {
  "use strict";
  const $ = (id) => document.getElementById(id);
  const KEY = "campus_active_ticket_code";
  const STAR = '<svg viewBox="0 0 24 24"><path d="M12 2.5l2.9 6 6.6.9-4.8 4.6 1.2 6.5L12 17.4 6.1 20.5l1.2-6.5L2.5 9.4l6.6-.9z"/></svg>';

  const S = {
    assets: {}, asset: null, type: "SOFTWARE",
    code: null, ticketId: null, stars: 5, rateChips: new Set(), es: null
  };

  /* ---------- helpers ---------- */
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

  function beep() {
    try {
      const C = window.AudioContext || window.webkitAudioContext; if (!C) return;
      const c = new C(), o = c.createOscillator(), g = c.createGain();
      o.frequency.setValueAtTime(660, c.currentTime);
      o.frequency.exponentialRampToValueAtTime(880, c.currentTime + .14);
      g.gain.setValueAtTime(.1, c.currentTime);
      g.gain.exponentialRampToValueAtTime(.001, c.currentTime + .28);
      o.connect(g); g.connect(c.destination); o.start(); o.stop(c.currentTime + .3);
    } catch (e) { /* ses desteklenmiyor */ }
  }

  /* ---------- cihaz seçici ---------- */
  async function loadAssets(preselect) {
    try {
      const data = await api("/api/assets");
      S.assets = {};
      const host = $("assetPicker");
      host.innerHTML = '<button type="button" class="asset-opt none active" data-code=""><b>Cihaz yok</b><span>Manuel yazacağım</span></button>';
      (data.assets || []).forEach((a) => {
        S.assets[a.assetCode.toUpperCase()] = a;
        const b = document.createElement("button");
        b.type = "button";
        b.className = "asset-opt" + (a.chronicFaulty ? " chronic" : "");
        b.dataset.code = a.assetCode;
        b.innerHTML = "<b>" + esc(a.assetCode) + "</b><span>" + esc(a.name) + "</span>";
        host.appendChild(b);
      });
      if (preselect && S.assets[preselect.toUpperCase()]) selectAsset(preselect.toUpperCase());
    } catch (e) { toast("Cihaz listesi yüklenemedi: " + e.message, "error"); }
  }

  $("assetPicker").addEventListener("click", (e) => {
    const b = e.target.closest(".asset-opt"); if (!b) return;
    selectAsset(b.dataset.code ? b.dataset.code.toUpperCase() : "");
  });

  function selectAsset(code) {
    document.querySelectorAll(".asset-opt").forEach((o) => o.classList.toggle("active", (o.dataset.code || "").toUpperCase() === code));
    const a = code ? S.assets[code] : null;
    S.asset = a || null;
    $("assetCard").classList.toggle("hidden", !a);
    if (!a) return;
    $("acCode").textContent = a.assetCode;
    $("acName").textContent = a.name;
    $("acSpecs").textContent = a.technicalSpecs;
    $("acLocation").textContent = a.location;
    $("acFaults").textContent = a.faultCount;
    const w = $("acWarranty");
    w.textContent = a.underWarranty ? "Garanti Kapsamında" : "Garanti Dışı";
    w.className = "badge " + (a.underWarranty ? "ok" : "no");
    $("acChronic").classList.toggle("hidden", !a.chronicFaulty);
    $("locationInput").value = a.location + " • " + a.name;
    $("warrantyInput").checked = !!a.underWarranty;
    setType(a.assetCategory === "LAB_COMPUTER" ? "SOFTWARE" : "HARDWARE");
    if (a.operatingSystem) {
      const os = a.operatingSystem.toLowerCase();
      $("os").value = os.includes("ubuntu") ? "Ubuntu / Linux" : os.includes("windows 10") ? "Windows 10" : "Windows 11";
    }
  }

  /* ---------- tür kartları ---------- */
  function setType(t) {
    S.type = t;
    document.querySelectorAll(".type-card").forEach((c) => c.classList.toggle("active", c.dataset.type === t));
    $("extraSoftware").classList.toggle("hidden", t !== "SOFTWARE");
    $("extraHardware").classList.toggle("hidden", t !== "HARDWARE");
    $("extraUrgent").classList.toggle("hidden", t !== "URGENT_FACILITY");
    if (t === "URGENT_FACILITY" && Number($("diffInput").value) < 9) $("diffInput").value = 9;
    updateDiff();
  }
  $("typeGrid").addEventListener("click", (e) => { const c = e.target.closest(".type-card"); if (c) setType(c.dataset.type); });

  /* ---------- zorluk ---------- */
  function updateDiff() {
    const v = Number($("diffInput").value);
    let label, cls;
    if (v <= 3) { label = "Basit"; cls = "d-easy"; }
    else if (v <= 5) { label = "Orta"; cls = "d-mid"; }
    else if (v <= 8) { label = "Uzman"; cls = "d-pro"; }
    else { label = "Kritik"; cls = "d-crit"; }
    const el = $("diffLabel");
    el.textContent = v + " · " + label;
    el.className = "diff-pill " + cls;
  }
  $("diffInput").addEventListener("input", updateDiff);

  /* ---------- hızlı etiketler ---------- */
  $("quickChips").addEventListener("click", (e) => {
    const c = e.target.closest(".chip"); if (!c) return;
    const t = $("descInput"), txt = c.dataset.text;
    if (!t.value.trim()) t.value = txt;
    else if (!t.value.toLowerCase().includes(txt.toLowerCase())) t.value = t.value.trim().replace(/[.,]$/, "") + ", " + txt.toLowerCase();
    t.focus();
  });

  /* ---------- form gönderimi ---------- */
  $("ticketForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const name = $("nameInput").value.trim(), loc = $("locationInput").value.trim(), desc = $("descInput").value.trim();
    if (!name || !loc || !desc) { toast("Ad Soyad, Konum/Cihaz ve Açıklama alanları zorunludur.", "warning"); return; }
    const btn = $("submitBtn"); btn.disabled = true;
    try {
      const data = await post("/api/tickets", {
        ticketType: S.type, requesterName: name, locationOrDevice: loc, description: desc,
        difficultyLevel: Number($("diffInput").value),
        assetCode: S.asset ? S.asset.assetCode : "",
        operatingSystem: $("os").value, remoteAccessAllowed: $("remoteAccess").checked,
        estimatedPartCost: Number($("partCostInput").value || 0), underWarranty: $("warrantyInput").checked,
        buildingBlock: $("blockInput").value.trim(), slaMinutes: Number($("slaInput").value || 30)
      });
      beep();
      toast("Talebiniz alındı: " + data.ticket.ticketCode, "success");
      openTracker(data.ticket, data.logs);
      $("ticketForm").reset();
      selectAsset(""); setType("SOFTWARE"); updateDiff();
      loadAssets();
    } catch (err) { toast(err.message, "error"); }
    finally { btn.disabled = false; }
  });

  /* ---------- takip ---------- */
  $("lookupForm").addEventListener("submit", (e) => {
    e.preventDefault();
    const c = $("lookupInput").value.trim().toUpperCase();
    if (c) loadTicket(c, false);
  });
  $("newBtn").addEventListener("click", () => {
    S.code = null; S.ticketId = null; localStorage.removeItem(KEY);
    history.replaceState({}, "", "/");
    $("trackView").classList.add("hidden"); $("formView").classList.remove("hidden");
    window.scrollTo({ top: 0, behavior: "smooth" });
  });

  async function loadTicket(code, silent) {
    try {
      const d = await api("/api/tickets/" + encodeURIComponent(code));
      openTracker(d.ticket, d.logs);
    } catch (err) { if (!silent) toast("Talep bulunamadı: " + code, "warning"); }
  }

  function openTracker(t, logs) {
    S.code = t.ticketCode; S.ticketId = t.id;
    localStorage.setItem(KEY, t.ticketCode);
    history.replaceState({}, "", "/?code=" + encodeURIComponent(t.ticketCode));
    $("formView").classList.add("hidden"); $("trackView").classList.remove("hidden");
    render(t, logs);
  }

  function render(t, logs) {
    S.ticketId = t.id;
    $("tCode").textContent = t.ticketCode;
    $("tUrgent").classList.toggle("hidden", !t.urgentBadge);
    $("tChronic").classList.toggle("hidden", !t.chronicAssetBonus);
    $("tTitle").textContent = t.locationOrDevice;
    $("tDesc").textContent = t.description;
    $("tClass").textContent = t.ticketClass;
    $("tPrio").textContent = "Öncelik " + t.priorityScore;
    $("tDiff").textContent = "Zorluk " + t.difficultyLevel + "/10";
    const ac = $("tAsset");
    ac.textContent = t.assetCode || ""; ac.classList.toggle("hidden", !t.assetCode);
    $("tDetails").textContent = t.specificDetails;

    const pb = $("tPart");
    if (t.usedPartName) {
      const pending = t.approvalStatus === "PENDING_APPROVAL";
      pb.className = "part-box " + (pending ? "pending" : "done");
      pb.textContent = (pending ? "Senior maliyet onayı bekleniyor: " : "Kullanılan parça: ") + t.usedPartName + " (" + Number(t.partCost).toFixed(0) + " TL)";
    } else pb.className = "part-box hidden";

    const step = Number(t.stepOrder || 1);
    $("stepper").style.setProperty("--prog", ((step - 1) / 3 * 75) + "%");
    document.querySelectorAll("#stepper li").forEach((li) => {
      const n = Number(li.dataset.step);
      li.classList.remove("done", "active");
      if (n < step || (n === 4 && step === 4)) li.classList.add("done");
      else if (n === step) li.classList.add("active");
    });

    const name = t.assignedTechnicianName || "Atanıyor...";
    $("tTechName").textContent = name;
    $("tAvatar").textContent = name.trim().charAt(0).toUpperCase() || "?";
    $("tTechSpec").textContent = t.assignedTechnicianSpecialty || "Otomatik yönlendirme";
    $("tTechRank").textContent = t.assignedTechnicianRank || "-";

    const rc = $("rateCard");
    if (t.status === "RESOLVED") {
      const wasHidden = rc.classList.contains("hidden");
      rc.classList.remove("hidden");
      if (t.rating) {
        $("rateForm").classList.add("hidden");
        const d = $("rateDone"); d.classList.remove("hidden");
        d.textContent = "Değerlendirmeniz kaydedildi: " + "★".repeat(t.rating) + "☆".repeat(5 - t.rating) + (t.ratingComment ? " — \"" + t.ratingComment + "\"" : "");
      } else {
        $("rateForm").classList.remove("hidden"); $("rateDone").classList.add("hidden");
        if (wasHidden) { paintStars(5); setTimeout(() => rc.scrollIntoView({ behavior: "smooth", block: "center" }), 200); }
      }
    } else rc.classList.add("hidden");

    const feed = $("feed"); feed.innerHTML = "";
    (logs || []).slice().reverse().forEach((l) => {
      const li = document.createElement("li");
      li.innerHTML = "<small><b>" + esc(l.sourceComponent) + "</b><span>" + hhmmss(l.createdAt) + "</span></small>" + esc(l.message);
      feed.appendChild(li);
    });
  }

  /* ---------- yıldız puanlama ---------- */
  (function buildStars() {
    const host = $("stars");
    for (let i = 1; i <= 5; i++) {
      const b = document.createElement("button");
      b.type = "button"; b.className = "star"; b.dataset.v = i; b.innerHTML = STAR;
      b.setAttribute("aria-label", i + " yıldız");
      host.appendChild(b);
    }
    host.addEventListener("click", (e) => { const b = e.target.closest(".star"); if (b) paintStars(Number(b.dataset.v)); });
  })();
  function paintStars(n) {
    S.stars = n;
    document.querySelectorAll(".star").forEach((s) => s.classList.toggle("on", Number(s.dataset.v) <= n));
  }
  $("rateChips").addEventListener("click", (e) => {
    const c = e.target.closest(".chip"); if (!c) return;
    const txt = c.dataset.text;
    if (S.rateChips.has(txt)) { S.rateChips.delete(txt); c.classList.remove("on"); } else { S.rateChips.add(txt); c.classList.add("on"); }
    const typed = $("rateComment").value.trim();
    const extra = typed && !Array.from(S.rateChips).some((x) => typed === Array.from(S.rateChips).join(", ")) ? typed : "";
    $("rateComment").value = Array.from(S.rateChips).join(", ") || extra;
  });
  $("rateBtn").addEventListener("click", async () => {
    if (!S.ticketId) return;
    const btn = $("rateBtn"); btn.disabled = true;
    try {
      await post("/api/tickets/" + S.ticketId + "/rate", { rating: S.stars, comment: $("rateComment").value.trim() });
      beep(); toast("Teşekkürler! " + S.stars + "/5 puanınız kaydedildi.", "success");
      await loadTicket(S.code, true);
    } catch (err) { toast(err.message, "error"); }
    finally { btn.disabled = false; }
  });

  /* ---------- SSE ---------- */
  function connect() {
    if (S.es) S.es.close();
    const es = new EventSource("/api/stream"); S.es = es;
    const badge = $("liveBadge");
    es.addEventListener("connected", () => { badge.className = "live-badge on"; badge.lastElementChild.textContent = "Canlı"; });
    es.addEventListener("ticket_update", (ev) => {
      try {
        const p = JSON.parse(ev.data);
        if (S.code && p.ticketCode === S.code) {
          loadTicket(S.code, true);
          if (p.eventType && p.eventType !== "CHAIN_STEP" && p.eventType !== "TICKET_CREATED") {
            beep();
            toast(p.message, p.eventType === "SLA_BREACHED" || p.eventType === "COST_APPROVAL_REQUIRED" ? "warning" : "success");
          }
        }
      } catch (e) { /* geçersiz olay */ }
    });
    es.onerror = () => { badge.className = "live-badge off"; badge.lastElementChild.textContent = "Yeniden bağlanıyor"; };
  }
  setInterval(() => { if (S.code && !document.hidden) loadTicket(S.code, true); }, 10000);

  /* ---------- başlangıç ---------- */
  updateDiff(); paintStars(5); connect();
  const m = location.pathname.match(/^\/device\/([^/]+)$/i);
  if (m) loadAssets(decodeURIComponent(m[1]));
  else {
    loadAssets();
    const c = new URLSearchParams(location.search).get("code") || localStorage.getItem(KEY);
    if (c) loadTicket(c, true);
  }
})();
