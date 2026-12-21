(() => {
  "use strict";

  const $ = (id) => document.getElementById(id);

  const VIEW_TITLES = {
    overview: "Genel Bakış & Grafikler",
    tickets: "Arıza Talepleri",
    assets: "Cihaz Envanteri",
    parts: "Yedek Parça Deposu",
    technicians: "Teknisyen Karnesi"
  };

  const TYPE_LABELS = {
    HARDWARE: "Donanım",
    SOFTWARE: "Yazılım",
    URGENT_FACILITY: "Acil Tesis"
  };

  const S = {
    view: "overview",
    filter: "ALL",
    search: "",
    url: location.origin,
    lanIp: "",
    tickets: [],
    parts: [],
    techs: [],
    assets: [],
    assetsMap: {},
    selectedCode: null,
    selectedLogs: [],
    logsOpen: false,
    newLogs: 0,
    busy: false,
    again: false,
    charts: { statusType: null, assetFaults: null, techLoad: null }
  };

  const esc = (v) => String(v == null ? "" : v)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");

  const hhmmss = (iso) => (iso && iso.indexOf("T") !== -1) ? iso.split("T")[1].substring(0, 8) : "";
  const formatDate = (iso) => (iso && iso.indexOf("T") !== -1) ? iso.split("T")[0] + " " + hhmmss(iso) : (iso || "-");
  const isBreached = (t) => t.status !== "RESOLVED" && (t.slaBreached || (t.slaDeadline && new Date(t.slaDeadline).getTime() <= Date.now()));

  function toast(msg, type) {
    const el = document.createElement("div");
    el.className = "toast " + (type || "success");
    el.textContent = msg;
    $("toastHost").appendChild(el);
    setTimeout(() => {
      el.classList.add("out");
      setTimeout(() => el.remove(), 260);
    }, 3400);
  }

  async function api(url, opts) {
    const res = await fetch(url, opts);
    let data = {};
    try { data = await res.json(); } catch (e) { /* boş gövde */ }
    if (!res.ok) throw new Error(data.error || ("İstek başarısız (" + res.status + ")"));
    return data;
  }

  const post = (url, body) => api(url, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body || {})
  });

  const patch = (url, body) => api(url, {
    method: "PATCH",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body || {})
  });

  /* ==================== NAVİGASYON & FİLTRELER ==================== */
  function setView(viewName) {
    if (!VIEW_TITLES[viewName]) return;
    S.view = viewName;
    $("pageTitle").textContent = VIEW_TITLES[viewName];
    document.querySelectorAll("#sidebarNav .sb-item").forEach((b) => {
      b.classList.toggle("active", b.dataset.view === viewName);
    });
    document.querySelectorAll(".view-pane").forEach((p) => {
      p.classList.toggle("hidden", p.id !== "view-" + viewName);
    });
    if (viewName === "overview") {
      updateCharts();
    }
  }

  $("sidebarNav").addEventListener("click", (e) => {
    const btn = e.target.closest(".sb-item[data-view]");
    if (btn) setView(btn.dataset.view);
  });

  $("filters").addEventListener("click", (e) => {
    const btn = e.target.closest(".f-btn[data-f]");
    if (!btn) return;
    S.filter = btn.dataset.f;
    document.querySelectorAll("#filters .f-btn").forEach((b) => b.classList.toggle("active", b === btn));
    renderTicketTables();
  });

  $("searchInput").addEventListener("input", (e) => {
    S.search = e.target.value.trim().toLowerCase();
    renderTicketTables();
    renderAssetsTable();
    renderPartsTable();
    renderTechsTable();
  });

  /* ==================== SUNUCU BİLGİSİ & QR MODAL ==================== */
  async function loadInfo() {
    try {
      const info = await api("/api/info");
      S.url = info.mobileUrl || location.origin;
      S.lanIp = info.lanIp || "";
      $("mobileUrl").textContent = S.url;
      $("mobileUrl").href = S.url;
      $("qrUrl").textContent = S.url;
      updateSseLabel();
    } catch (e) {
      toast("Sunucu bilgisi alınamadı.", "error");
    }
  }

  function openQrModal(title, desc, imgUrl, targetUrl) {
    $("qrModalTitle").textContent = title;
    $("qrModalDesc").textContent = desc;
    $("qrModalImg").src = imgUrl;
    $("qrUrl").textContent = targetUrl;
    $("qrModal").classList.remove("hidden");
  }

  $("qrBtn").addEventListener("click", () => {
    openQrModal(
      "Mobil Portal Bağlantı QR Kodu",
      "Aynı yerel ağdaki telefondan QR kodu okutarak destek portalına bağlanın.",
      "/api/qr",
      S.url
    );
  });
  $("qrClose").addEventListener("click", () => $("qrModal").classList.add("hidden"));
  $("qrModal").addEventListener("click", (e) => {
    if (e.target === $("qrModal")) $("qrModal").classList.add("hidden");
  });

  $("copyBtn").addEventListener("click", async () => {
    try {
      await navigator.clipboard.writeText(S.url);
      toast("Bağlantı kopyalandı: " + S.url);
    } catch (e) {
      const ta = document.createElement("textarea");
      ta.value = S.url;
      document.body.appendChild(ta);
      ta.select();
      try {
        document.execCommand("copy");
        toast("Bağlantı kopyalandı: " + S.url);
      } catch (e2) {
        toast("Bağlantı: " + S.url, "warning");
      }
      ta.remove();
    }
  });

  /* ==================== VERİ YÜKLEME ==================== */
  async function loadAllData() {
    if (S.busy) { S.again = true; return; }
    S.busy = true;
    try {
      const [ticketRes, assetRes] = await Promise.all([
        api("/api/tickets"),
        api("/api/assets")
      ]);
      S.tickets = ticketRes.tickets || [];
      S.parts = ticketRes.parts || [];
      S.techs = ticketRes.technicians || [];
      S.assets = assetRes.assets || [];
      S.assetsMap = {};
      S.assets.forEach((a) => { S.assetsMap[a.assetCode.toUpperCase()] = a; });

      renderKpis(ticketRes.stats || {});
      renderTicketTables();
      renderAssetsTable();
      renderPartsTable();
      renderTechsTable();
      updateCharts();

      if (S.selectedCode) {
        const exists = S.tickets.find((t) => t.ticketCode === S.selectedCode);
        if (exists) {
          await refreshDrawer(S.selectedCode, true);
        } else {
          closeTicketDrawer();
        }
      }
    } catch (e) {
      toast("Veriler yüklenemedi: " + e.message, "error");
    } finally {
      S.busy = false;
      if (S.again) { S.again = false; loadAllData(); }
    }
  }

  /* ==================== KPI ŞERİDİ ==================== */
  function renderKpis(stats) {
    const openCount = stats.open != null ? stats.open : S.tickets.filter((t) => t.status !== "RESOLVED").length;
    const riskyCount = S.tickets.filter((t) => t.status !== "RESOLVED" && (t.urgentBadge || isBreached(t))).length;
    const approvalCount = S.tickets.filter((t) => t.approvalStatus === "PENDING_APPROVAL").length;

    const ratedTechs = S.techs.filter((t) => t.ratingCount > 0);
    const totalVotes = ratedTechs.reduce((acc, t) => acc + t.ratingCount, 0);
    const avgRating = totalVotes > 0
      ? (ratedTechs.reduce((acc, t) => acc + (t.averageRating * t.ratingCount), 0) / totalVotes)
      : null;

    $("kOpen").textContent = openCount;
    $("kOpenSub").textContent = "Toplam " + S.tickets.length + " talep";
    $("navOpenBadge").textContent = openCount;

    $("kUrgent").textContent = riskyCount;
    $("kApproval").textContent = approvalCount;
    const fBadge = $("filterApprovalBadge");
    if (fBadge) {
      fBadge.textContent = approvalCount;
      fBadge.classList.toggle("has-pending", approvalCount > 0);
    }

    if (avgRating !== null) {
      $("kRating").textContent = avgRating.toFixed(2) + " / 5";
      $("kRatingSub").textContent = totalVotes + " değerlendirme";
    } else {
      $("kRating").textContent = "-";
      $("kRatingSub").textContent = "Henüz değerlendirme yok";
    }
  }

  /* ==================== DURUM ROZETLERİ & SLA ==================== */
  function statusPillInfo(t) {
    if (t.status === "RESOLVED") return { text: "Tamamlandı", cls: "pill-success" };
    if (t.approvalStatus === "PENDING_APPROVAL") return { text: "Onay Bekliyor", cls: "pill-warning" };
    if (t.status === "IN_PROGRESS") return { text: "Onarılıyor", cls: "pill-info" };
    if (t.status === "ASSIGNED") return { text: "Atandı", cls: "pill-neutral" };
    return { text: "Açık", cls: "pill-neutral" };
  }

  function slaInfo(t) {
    if (t.status === "RESOLVED") return { text: "Kapandı", cls: "ok" };
    if (isBreached(t)) return { text: "SLA Aşıldı", cls: "bad" };
    const diff = Math.max(0, Math.floor((new Date(t.slaDeadline).getTime() - Date.now()) / 1000));
    const mm = String(Math.floor(diff / 60)).padStart(2, "0");
    const ss = String(diff % 60).padStart(2, "0");
    return { text: mm + ":" + ss, cls: diff <= 300 ? "warn" : "" };
  }

  /* ==================== ARIZA TALEPLERİ TABLOSU ==================== */
  function getFilteredTickets() {
    return S.tickets.filter((t) => {
      if (S.filter === "ACTIVE" && t.status === "RESOLVED") return false;
      if (S.filter === "APPROVAL" && t.approvalStatus !== "PENDING_APPROVAL") return false;
      if (S.filter === "RESOLVED" && t.status !== "RESOLVED") return false;
      if (S.search) {
        const hay = [
          t.ticketCode, t.locationOrDevice, t.description, t.assetCode,
          t.requesterName, t.assignedTechnicianName, t.ticketType
        ].join(" ").toLowerCase();
        if (!hay.includes(S.search)) return false;
      }
      return true;
    });
  }

  function buildTicketRows(list) {
    if (!list.length) {
      return '<tr><td colspan="7" class="empty-cell">Seçili filtre veya arama kriterine uygun talep bulunamadı.</td></tr>';
    }
    return list.map((t) => {
      const st = statusPillInfo(t);
      const sl = slaInfo(t);
      const isPending = t.approvalStatus === "PENDING_APPROVAL";
      const prioCls = t.priorityScore >= 85 ? "high" : t.priorityScore >= 60 ? "med" : "";
      const selectedCls = S.selectedCode === t.ticketCode ? " selected" : "";
      const pendingCls = isPending ? " row-pending" : "";
      const typeText = TYPE_LABELS[t.ticketType] || t.ticketClass || t.ticketType;

      return '<tr class="clickable' + pendingCls + selectedCls + '" data-code="' + esc(t.ticketCode) + '">' +
        '<td><span class="mono-code">' + esc(t.ticketCode) + '</span></td>' +
        '<td>' +
          '<div class="subj-main">' +
            '<span>' + esc(t.locationOrDevice) + '</span>' +
            (t.assetCode ? '<span class="pill pill-neutral">' + esc(t.assetCode) + '</span>' : "") +
            (t.chronicAssetBonus ? '<span class="pill pill-danger">Kronik</span>' : "") +
            (t.urgentBadge ? '<span class="pill pill-danger">Acil</span>' : "") +
          '</div>' +
          '<div class="subj-sub">' + esc(t.requesterName) + ' — ' + esc(t.description) +
            (isPending && t.usedPartName ? ' · Parça: ' + esc(t.usedPartName) + ' (' + Number(t.partCost).toLocaleString("tr-TR") + ' TL)' : "") +
          '</div>' +
        '</td>' +
        '<td><span class="pill pill-neutral">' + esc(typeText) + '</span></td>' +
        '<td><span class="prio-badge ' + prioCls + '">' + t.priorityScore + '</span></td>' +
        '<td><span class="sla-cell ' + sl.cls + '" data-sla="' + esc(t.slaDeadline || "") + '" data-done="' + (t.status === "RESOLVED" ? 1 : 0) + '" data-breach="' + (t.slaBreached ? 1 : 0) + '">' + sl.text + '</span></td>' +
        '<td class="tech-cell"><strong>' + esc(t.assignedTechnicianName) + '</strong><span>' + esc(t.assignedTechnicianRank) + '</span></td>' +
        '<td><div class="status-cell"><span class="pill ' + st.cls + '">' + st.text + '</span>' +
          (isPending ? '<button type="button" class="btn btn-warning btn-xs" data-row-approve="' + t.id + '">Senior Onayı Ver</button>' : "") +
        '</div></td>' +
      '</tr>';
    }).join("");
  }

  function renderTicketTables() {
    const list = getFilteredTickets();
    const html = buildTicketRows(list);
    $("overviewTicketsBody").innerHTML = html;
    $("ticketsBody").innerHTML = html;
    const label = list.length + " talep";
    $("overviewTableCount").textContent = label;
    $("ticketsTableCount").textContent = label;
  }

  async function onTicketRowClick(e) {
    const approveBtn = e.target.closest("button[data-row-approve]");
    if (approveBtn) {
      e.stopPropagation();
      approveBtn.disabled = true;
      try {
        await post("/api/tickets/" + approveBtn.dataset.rowApprove + "/approve-part");
        toast("Senior maliyet onayı verildi ve parça stoktan düşüldü.");
        await Promise.all([loadAllData(), loadLogs()]);
      } catch (err) {
        toast(err.message, "error");
        approveBtn.disabled = false;
      }
      return;
    }
    const row = e.target.closest("tr[data-code]");
    if (!row) return;
    openTicketDrawer(row.dataset.code);
  }
  $("overviewTicketsBody").addEventListener("click", onTicketRowClick);
  $("ticketsBody").addEventListener("click", onTicketRowClick);

  /* ==================== CİHAZ ENVANTERİ, DEPO, TEKNİSYEN TABLOLARI ==================== */
  function renderAssetsTable() {
    const list = S.assets.filter((a) => {
      if (!S.search) return true;
      return [a.assetCode, a.name, a.location, a.technicalSpecs].join(" ").toLowerCase().includes(S.search);
    });
    $("assetsTableCount").textContent = list.length + " cihaz";
    if (!list.length) {
      $("assetsBody").innerHTML = '<tr><td colspan="6" class="empty-cell">Kayıtlı cihaz bulunamadı.</td></tr>';
      return;
    }
    $("assetsBody").innerHTML = list.map((a) => {
      const wPill = a.underWarranty
        ? '<span class="pill pill-success">Garanti Kapsamında</span>'
        : '<span class="pill pill-neutral">Garanti Dışı</span>';
      const fPill = a.chronicFaulty
        ? '<span class="pill pill-danger">' + a.faultCount + ' Arıza · Kronik</span>'
        : '<span class="pill pill-neutral">' + a.faultCount + ' Arıza</span>';
      return '<tr>' +
        '<td><span class="mono-code">' + esc(a.assetCode) + '</span></td>' +
        '<td><div class="subj-main"><span>' + esc(a.name) + '</span></div><div class="subj-sub">' + esc(a.technicalSpecs) + '</div></td>' +
        '<td>' + esc(a.location) + '</td>' +
        '<td>' + wPill + '<div class="subj-sub">Bitiş: ' + esc(a.warrantyEndDate) + '</div></td>' +
        '<td>' + fPill + '</td>' +
        '<td><button type="button" class="btn btn-sm" data-asset-qr="' + esc(a.assetCode) + '">QR Göster</button></td>' +
      '</tr>';
    }).join("");
  }

  $("assetsBody").addEventListener("click", (e) => {
    const btn = e.target.closest("button[data-asset-qr]");
    if (!btn) return;
    const asset = S.assetsMap[btn.dataset.assetQr.toUpperCase()];
    if (!asset) return;
    openQrModal(
      asset.assetCode + " — Cihaz QR Künyesi",
      asset.name + " (" + asset.location + ") için doğrudan arıza bildirim QR kodu.",
      asset.qrImageUrl,
      asset.deviceUrl
    );
  });

  function renderPartsTable() {
    const list = S.parts.filter((p) => !S.search || p.partName.toLowerCase().includes(S.search));
    $("partsTableCount").textContent = list.length + " parça";
    if (!list.length) {
      $("partsBody").innerHTML = '<tr><td colspan="5" class="empty-cell">Yedek parça bulunamadı.</td></tr>';
      return;
    }
    $("partsBody").innerHTML = list.map((p) => {
      const policy = p.requiresSeniorApproval
        ? '<span class="pill pill-warning">Senior Onayı Gerekli</span>'
        : '<span class="pill pill-neutral">Otomatik Onay</span>';
      const stockPill = p.stockQuantity <= 0
        ? '<span class="pill pill-danger">Tükendi</span>'
        : p.stockQuantity <= 2
          ? '<span class="pill pill-warning">Kritik Stok</span>'
          : '<span class="pill pill-success">Yeterli</span>';
      return '<tr>' +
        '<td><strong>' + esc(p.partName) + '</strong></td>' +
        '<td class="mono-code">' + Number(p.unitPrice).toLocaleString("tr-TR") + ' TL</td>' +
        '<td>' + policy + '</td>' +
        '<td class="mono-code">' + p.stockQuantity + ' adet</td>' +
        '<td>' + stockPill + '</td>' +
      '</tr>';
    }).join("");
  }

  function renderTechsTable() {
    const list = S.techs.filter((t) => !S.search || [t.fullName, t.specialty, t.rankTitle].join(" ").toLowerCase().includes(S.search));
    $("techsTableCount").textContent = list.length + " teknisyen";
    if (!list.length) {
      $("techsBody").innerHTML = '<tr><td colspan="6" class="empty-cell">Teknisyen bulunamadı.</td></tr>';
      return;
    }
    const maxLoad = Math.max(5, ...S.techs.map((t) => t.activeTicketCount));
    $("techsBody").innerHTML = list.map((t) => {
      const rankPill = t.rankTitle === "SeniorTech"
        ? '<span class="pill pill-info">SeniorTech</span>'
        : '<span class="pill pill-neutral">JuniorTech</span>';
      const pct = Math.min(100, Math.round((t.activeTicketCount / maxLoad) * 100));
      const ratingText = t.ratingCount > 0
        ? '<strong>' + Number(t.averageRating).toFixed(2) + ' / 5</strong> <span style="color:#64748B">(' + t.ratingCount + ' oy)</span>'
        : '<span style="color:#64748B">Henüz oy yok</span>';
      return '<tr>' +
        '<td><strong>' + esc(t.fullName) + '</strong></td>' +
        '<td>' + rankPill + '</td>' +
        '<td>' + esc(t.specialty) + '</td>' +
        '<td class="mono-code">1 – ' + t.maxDifficultyLimit + ' / 10</td>' +
        '<td><div class="bar-wrap"><div class="bar-track"><div class="bar-fill" style="width:' + pct + '%"></div></div><span class="bar-val">' + t.activeTicketCount + '</span></div></td>' +
        '<td>' + ratingText + '</td>' +
      '</tr>';
    }).join("");
  }

  /* ==================== CHART.JS CANLI GRAFİKLER ==================== */
  function updateCharts() {
    if (typeof Chart === "undefined") return;

    // 1. Durum & Tür Dağılımı (Doughnut)
    const hwOpen = S.tickets.filter((t) => t.status !== "RESOLVED" && t.ticketType === "HARDWARE").length;
    const swOpen = S.tickets.filter((t) => t.status !== "RESOLVED" && t.ticketType === "SOFTWARE").length;
    const ufOpen = S.tickets.filter((t) => t.status !== "RESOLVED" && t.ticketType === "URGENT_FACILITY").length;
    const resolved = S.tickets.filter((t) => t.status === "RESOLVED").length;

    const statusData = [hwOpen, swOpen, ufOpen, resolved];
    if (!S.charts.statusType) {
      S.charts.statusType = new Chart($("chartStatusType").getContext("2d"), {
        type: "doughnut",
        data: {
          labels: ["Donanım (Açık)", "Yazılım (Açık)", "Acil Tesis (Açık)", "Tamamlandı"],
          datasets: [{
            data: statusData,
            backgroundColor: ["#2563EB", "#64748B", "#DC2626", "#16A34A"],
            borderColor: "#FFFFFF",
            borderWidth: 2
          }]
        },
        options: {
          responsive: true,
          maintainAspectRatio: false,
          cutout: "62%",
          plugins: {
            legend: {
              position: "right",
              labels: { boxWidth: 11, padding: 10, font: { size: 11.5 }, color: "#334155" }
            }
          }
        }
      });
    } else {
      S.charts.statusType.data.datasets[0].data = statusData;
      S.charts.statusType.update();
    }

    // 2. Cihaz Bazlı Arıza Yoğunluğu (Horizontal Bar)
    const sortedAssets = S.assets.slice().sort((a, b) => b.faultCount - a.faultCount);
    const assetLabels = sortedAssets.map((a) => a.assetCode);
    const assetCounts = sortedAssets.map((a) => a.faultCount);
    const assetColors = sortedAssets.map((a) => a.chronicFaulty ? "#DC2626" : "#334155");

    if (!S.charts.assetFaults) {
      S.charts.assetFaults = new Chart($("chartAssetFaults").getContext("2d"), {
        type: "bar",
        data: {
          labels: assetLabels,
          datasets: [{
            label: "Arıza Sayısı",
            data: assetCounts,
            backgroundColor: assetColors,
            borderRadius: 4,
            barThickness: 18
          }]
        },
        options: {
          indexAxis: "y",
          responsive: true,
          maintainAspectRatio: false,
          plugins: {
            legend: { display: false },
            tooltip: {
              callbacks: {
                afterLabel: (ctx) => {
                  const a = sortedAssets[ctx.dataIndex];
                  return a && a.chronicFaulty ? "Durum: Kronik Arızalı (+20 Öncelik)" : "Durum: Normal";
                }
              }
            }
          },
          scales: {
            x: { beginAtZero: true, ticks: { stepSize: 1, color: "#64748B", font: { size: 11 } }, grid: { color: "#F1F5F9" } },
            y: { ticks: { color: "#334155", font: { size: 11.5, family: "monospace" } }, grid: { display: false } }
          }
        }
      });
    } else {
      S.charts.assetFaults.data.labels = assetLabels;
      S.charts.assetFaults.data.datasets[0].data = assetCounts;
      S.charts.assetFaults.data.datasets[0].backgroundColor = assetColors;
      S.charts.assetFaults.update();
    }

    // 3. Teknisyen İş Yükü & Puanı (Grouped Bar)
    const techLabels = S.techs.map((t) => t.fullName.split(" ")[0]);
    const techLoads = S.techs.map((t) => t.activeTicketCount);
    const techRatings = S.techs.map((t) => Number((t.averageRating || 0).toFixed(2)));

    if (!S.charts.techLoad) {
      S.charts.techLoad = new Chart($("chartTechLoad").getContext("2d"), {
        type: "bar",
        data: {
          labels: techLabels,
          datasets: [
            {
              label: "Aktif İş Yükü",
              data: techLoads,
              backgroundColor: "#1D4ED8",
              borderRadius: 3,
              barPercentage: 0.75
            },
            {
              label: "Ort. Puan (0-5)",
              data: techRatings,
              backgroundColor: "#D97706",
              borderRadius: 3,
              barPercentage: 0.75
            }
          ]
        },
        options: {
          responsive: true,
          maintainAspectRatio: false,
          plugins: {
            legend: {
              position: "bottom",
              labels: { boxWidth: 10, padding: 10, font: { size: 11.5 }, color: "#334155" }
            }
          },
          scales: {
            x: { ticks: { color: "#334155", font: { size: 11.5 } }, grid: { display: false } },
            y: { beginAtZero: true, suggestedMax: 5, ticks: { stepSize: 1, color: "#64748B", font: { size: 11 } }, grid: { color: "#F1F5F9" } }
          }
        }
      });
    } else {
      S.charts.techLoad.data.labels = techLabels;
      S.charts.techLoad.data.datasets[0].data = techLoads;
      S.charts.techLoad.data.datasets[1].data = techRatings;
      S.charts.techLoad.update();
    }
  }

  /* ==================== SAĞ DETAY ÇEKMECESİ (SLIDE-OVER) ==================== */
  async function openTicketDrawer(code) {
    closeLogsDrawer();
    S.selectedCode = code;
    renderTicketTables();
    $("ticketDrawer").classList.add("open");
    $("ticketDrawer").setAttribute("aria-hidden", "false");
    $("drawerBackdrop").classList.remove("hidden");
    await refreshDrawer(code, false);
  }

  function closeTicketDrawer() {
    S.selectedCode = null;
    $("ticketDrawer").classList.remove("open");
    $("ticketDrawer").setAttribute("aria-hidden", "true");
    if (!S.logsOpen) $("drawerBackdrop").classList.add("hidden");
    renderTicketTables();
  }

  async function refreshDrawer(code, silent) {
    try {
      const data = await api("/api/tickets/" + encodeURIComponent(code));
      S.selectedLogs = data.logs || [];
      renderDrawerContent(data.ticket, S.selectedLogs);
    } catch (e) {
      if (!silent) toast("Talep detayı yüklenemedi: " + e.message, "error");
    }
  }

  function logEventClass(evType) {
    if (evType === "SLA_BREACHED" || evType === "CHRONIC_ASSET_ALERT") return "ev-danger";
    if (evType === "COST_APPROVAL_REQUIRED") return "ev-warning";
    if (evType === "STATUS_RESOLVED" || evType === "PART_APPROVED" || evType === "TICKET_RATED") return "ev-success";
    return "ev-info";
  }

  function renderDrawerContent(t, logs) {
    if (!t) return;
    const st = statusPillInfo(t);
    const sl = slaInfo(t);
    const done = t.status === "RESOLVED";
    const pending = t.approvalStatus === "PENDING_APPROVAL";
    const br = isBreached(t);
    const canStart = t.status === "OPEN" || t.status === "ASSIGNED";
    const canEscalate = !done && t.assignedTechnicianRank !== "SeniorTech";
    const asset = t.assetCode ? S.assetsMap[t.assetCode.toUpperCase()] : null;

    $("dCode").textContent = t.ticketCode;
    $("dStatusPill").textContent = st.text;
    $("dStatusPill").className = "pill " + st.cls;

    const partOptions = S.parts.map((p) =>
      '<option value="' + p.id + '"' + (p.stockQuantity <= 0 ? " disabled" : "") + '>' +
      esc(p.partName) + ' — ' + Number(p.unitPrice).toLocaleString("tr-TR") + ' TL (Stok: ' + p.stockQuantity + ')</option>'
    ).join("");

    let assetHtml = "";
    if (asset) {
      assetHtml = '<div class="sd-section">' +
        '<h4 class="sd-section-title">Cihaz Künyesi</h4>' +
        '<div class="asset-box' + (asset.chronicFaulty ? " chronic" : "") + '">' +
          '<div class="asset-box-top">' +
            '<span class="mono-code">' + esc(asset.assetCode) + '</span>' +
            '<span class="pill ' + (asset.underWarranty ? "pill-success" : "pill-neutral") + '">' +
              (asset.underWarranty ? "Garanti Kapsamında" : "Garanti Dışı") +
            '</span>' +
          '</div>' +
          '<strong>' + esc(asset.name) + '</strong>' +
          '<div class="asset-specs">' + esc(asset.technicalSpecs) + '</div>' +
          '<div class="asset-meta-row">' +
            '<span>Konum: <b>' + esc(asset.location) + '</b></span>' +
            '<span>Geçmiş arıza: <b>' + asset.faultCount + '</b>' + (asset.chronicFaulty ? ' (Kronik)' : '') + '</span>' +
          '</div>' +
        '</div>' +
      '</div>';
    }

    let partSummaryHtml = "";
    if (t.usedPartName) {
      const pCls = pending ? "pending" : "approved";
      partSummaryHtml = '<div class="part-summary ' + pCls + '">' +
        '<div><strong>' + esc(t.usedPartName) + '</strong> — ' + Number(t.partCost).toLocaleString("tr-TR") + ' TL</div>' +
        '<div>Durum: ' + esc(t.approvalStatusLabel) + '</div>' +
        (pending ? '<div class="part-summary-actions"><button type="button" class="btn btn-warning btn-sm" data-act="approve" data-id="' + t.id + '">Senior Onayı Ver</button></div>' : "") +
      '</div>';
    }

    const timelineHtml = (logs && logs.length)
      ? '<ul class="timeline">' + logs.map((l) =>
          '<li class="' + logEventClass(l.eventType) + '">' +
            '<div class="tl-head"><strong>' + esc(l.sourceComponent) + '</strong><span>' + hhmmss(l.createdAt) + '</span></div>' +
            '<div>' + esc(l.message) + '</div>' +
          '</li>'
        ).join("") + '</ul>'
      : '<div style="font-size:12.5px;color:#64748B">Henüz kayıt bulunmuyor.</div>';

    $("drawerBody").innerHTML =
      '<div>' +
        '<div class="sd-pills">' +
          '<span class="pill pill-neutral">' + esc(TYPE_LABELS[t.ticketType] || t.ticketClass) + '</span>' +
          '<span class="prio-badge ' + (t.priorityScore >= 85 ? "high" : t.priorityScore >= 60 ? "med" : "") + '">Öncelik ' + t.priorityScore + '</span>' +
          '<span class="sla-cell ' + sl.cls + '" data-sla="' + esc(t.slaDeadline || "") + '" data-done="' + (done ? 1 : 0) + '" data-breach="' + (t.slaBreached ? 1 : 0) + '">' + sl.text + '</span>' +
          (t.chronicAssetBonus ? '<span class="pill pill-danger">Kronik +20</span>' : "") +
          (t.urgentBadge ? '<span class="pill pill-danger">Acil</span>' : "") +
        '</div>' +
        '<h3 class="sd-title">' + esc(t.locationOrDevice) + '</h3>' +
        '<p class="sd-desc">' + esc(t.description) + '</p>' +
      '</div>' +

      '<div class="sd-section">' +
        '<h4 class="sd-section-title">Talep Bilgileri</h4>' +
        '<div class="kv-grid">' +
          '<div class="kv-item"><span>Talep Eden</span><strong>' + esc(t.requesterName) + '</strong></div>' +
          '<div class="kv-item"><span>Atanan Teknisyen</span><strong>' + esc(t.assignedTechnicianName) + ' (' + esc(t.assignedTechnicianRank) + ')</strong></div>' +
          '<div class="kv-item"><span>Zorluk Seviyesi</span><strong>' + t.difficultyLevel + ' / 10</strong></div>' +
          '<div class="kv-item"><span>Oluşturulma</span><strong>' + esc(formatDate(t.createdAt)) + '</strong></div>' +
        '</div>' +
        '<div style="margin-top:8px;font-size:12px;color:#475569">' + esc(t.specificDetails) + '</div>' +
      '</div>' +

      assetHtml +

      '<div class="sd-section">' +
        '<h4 class="sd-section-title">Durum Aksiyonları</h4>' +
        '<div class="action-row">' +
          (canStart ? '<button type="button" class="btn btn-primary" data-act="start" data-id="' + t.id + '">Onarıma Başla</button>' : "") +
          (!done ? '<button type="button" class="btn btn-success" data-act="resolve" data-id="' + t.id + '">Tamamlandı Yap</button>' : '<span class="pill pill-success">Bu talep çözüldü olarak kapatıldı</span>') +
          (canEscalate ? '<button type="button" class="btn" data-act="up" data-id="' + t.id + '">Senior\'a Yükselt</button>' : "") +
          (!done && !br ? '<button type="button" class="btn btn-danger-outline" data-act="sla" data-id="' + t.id + '">SLA Test Et</button>' : "") +
        '</div>' +
      '</div>' +

      '<div class="sd-section">' +
        '<h4 class="sd-section-title">Yedek Parça &amp; Maliyet Onayı</h4>' +
        partSummaryHtml +
        (!done
          ? '<div class="part-form">' +
              '<select id="drawerPartSelect"><option value="">Stoktan yedek parça seç...</option>' + partOptions + '</select>' +
              '<button type="button" class="btn btn-primary" data-act="part" data-id="' + t.id + '">Ekle</button>' +
            '</div>'
          : (!t.usedPartName ? '<div style="font-size:12.5px;color:#64748B">Bu talepte yedek parça kullanılmadı.</div>' : "")) +
      '</div>' +

      (t.rating
        ? '<div class="sd-section"><h4 class="sd-section-title">Kullanıcı Değerlendirmesi</h4>' +
          '<div class="rating-box"><strong>' + t.rating + ' / 5 Puan</strong>' +
          (t.ratingComment ? '<div style="margin-top:4px;color:#475569">"' + esc(t.ratingComment) + '"</div>' : '') +
          '</div></div>'
        : "") +

      '<div class="sd-section">' +
        '<h4 class="sd-section-title">Zaman Çizelgesi (Activity Timeline)</h4>' +
        timelineHtml +
      '</div>';
  }

  $("drawerBody").addEventListener("click", async (e) => {
    const btn = e.target.closest("button[data-act]");
    if (!btn) return;
    const id = btn.dataset.id;
    const act = btn.dataset.act;
    btn.disabled = true;

    try {
      if (act === "start") {
        await patch("/api/tickets/" + id + "/status", { status: "IN_PROGRESS" });
        toast("Talep onarım sürecine alındı.");
      } else if (act === "resolve") {
        await patch("/api/tickets/" + id + "/status", { status: "RESOLVED" });
        toast("Talep tamamlandı. Kullanıcıya değerlendirme formu iletildi.");
      } else if (act === "up") {
        await post("/api/tickets/" + id + "/escalate");
        toast("Talep SeniorTech seviyesine yükseltildi.");
      } else if (act === "approve") {
        await post("/api/tickets/" + id + "/approve-part");
        toast("Senior maliyet onayı verildi ve stoktan 1 adet düşüldü.");
      } else if (act === "sla") {
        await post("/api/tickets/" + id + "/expire-sla");
        toast("SLA aşım testi tetiklendi.", "warning");
      } else if (act === "part") {
        const sel = $("drawerPartSelect");
        if (!sel || !sel.value) {
          toast("Lütfen önce bir yedek parça seçin.", "warning");
          btn.disabled = false;
          return;
        }
        const res = await post("/api/tickets/" + id + "/parts", { partId: Number(sel.value) });
        if (res.ticket && res.ticket.approvalStatus === "PENDING_APPROVAL") {
          toast("1.000 TL üzeri parça: Senior maliyet onayı bekleniyor.", "warning");
        } else {
          toast("Parça eklendi ve stoktan 1 adet düşüldü.");
        }
      }
      await Promise.all([loadAllData(), loadLogs()]);
    } catch (err) {
      toast(err.message, "error");
      btn.disabled = false;
    }
  });

  $("drawerCloseBtn").addEventListener("click", closeTicketDrawer);
  $("drawerBackdrop").addEventListener("click", () => {
    closeTicketDrawer();
    closeLogsDrawer();
  });

  /* ==================== SİSTEM GÜNLÜĞÜ (OOP) ÇEKMECESİ ==================== */
  function openLogsDrawer() {
    closeTicketDrawer();
    S.logsOpen = true;
    S.newLogs = 0;
    $("logBadge").classList.add("hidden");
    $("logsDrawer").classList.add("open");
    $("logsDrawer").setAttribute("aria-hidden", "false");
    $("drawerBackdrop").classList.remove("hidden");
    loadLogs();
  }

  function closeLogsDrawer() {
    S.logsOpen = false;
    $("logsDrawer").classList.remove("open");
    $("logsDrawer").setAttribute("aria-hidden", "true");
    if (!S.selectedCode) $("drawerBackdrop").classList.add("hidden");
  }

  $("openLogsBtn").addEventListener("click", () => {
    if (S.logsOpen) closeLogsDrawer();
    else openLogsDrawer();
  });
  $("logsCloseBtn").addEventListener("click", closeLogsDrawer);

  document.addEventListener("keydown", (e) => {
    if (e.key === "Escape") {
      closeTicketDrawer();
      closeLogsDrawer();
      $("qrModal").classList.add("hidden");
    }
  });

  async function loadLogs() {
    try {
      const data = await api("/api/logs");
      $("console").innerHTML = (data.logs || []).map((l) =>
        '<div class="log-entry ' + esc(l.eventType) + '">' +
          '<div class="log-meta"><b>[' + esc(l.sourceComponent) + ']</b><span>' + hhmmss(l.createdAt) + '</span></div>' +
          '<span class="log-code">' + esc(l.ticketCode || "SYS") + '</span>' + esc(l.message) +
        '</div>'
      ).join("") || '<div style="color:#94A3B8">Henüz sistem günlüğü kaydı yok.</div>';
    } catch (e) { /* sessiz */ }
  }

  /* ==================== CANLI SLA SAYACI ==================== */
  setInterval(() => {
    document.querySelectorAll(".sla-cell[data-sla]").forEach((el) => {
      if (el.dataset.done === "1" || !el.dataset.sla) return;
      const diff = Math.floor((new Date(el.dataset.sla).getTime() - Date.now()) / 1000);
      if (el.dataset.breach === "1" || diff <= 0) {
        el.textContent = "SLA Aşıldı";
        el.className = "sla-cell bad";
      } else {
        const mm = String(Math.floor(diff / 60)).padStart(2, "0");
        const ss = String(diff % 60).padStart(2, "0");
        el.textContent = mm + ":" + ss;
        el.className = "sla-cell" + (diff <= 300 ? " warn" : "");
      }
    });
  }, 1000);

  /* ==================== SSE CANLI BAĞLANTI ==================== */
  let sseConnected = false;
  function updateSseLabel() {
    const badge = $("sseBadge");
    const lbl = $("sseLabel");
    if (sseConnected) {
      badge.className = "net-badge on";
      lbl.textContent = S.lanIp ? ("LAN " + S.lanIp + " · Canlı") : "Yerel Ağ · Canlı";
    } else {
      badge.className = "net-badge off";
      lbl.textContent = "Yeniden bağlanıyor";
    }
  }

  function connectSse() {
    const es = new EventSource("/api/stream");
    es.addEventListener("connected", () => {
      sseConnected = true;
      updateSseLabel();
    });
    es.addEventListener("ticket_update", (ev) => {
      try {
        const p = JSON.parse(ev.data);
        if (p.eventType === "TICKET_CREATED") toast("Yeni talep: " + p.ticketCode + " (" + (p.ticketClass || "") + ")");
        else if (p.eventType === "TICKET_RATED") toast(p.message);
        else if (p.eventType === "SLA_BREACHED") toast(p.message, "error");
        else if (p.eventType === "COST_APPROVAL_REQUIRED") toast(p.message, "warning");
        else if (p.eventType === "CHRONIC_ASSET_ALERT") toast(p.message, "warning");

        if (!S.logsOpen) {
          S.newLogs++;
          const b = $("logBadge");
          b.textContent = S.newLogs;
          b.classList.remove("hidden");
        }
      } catch (e) { /* geçersiz olay */ }
      loadAllData();
      loadLogs();
    });
    es.onerror = () => {
      sseConnected = false;
      updateSseLabel();
    };
  }

  /* ==================== BAŞLAT ==================== */
  loadInfo();
  loadAllData();
  loadLogs();
  connectSse();
})();
