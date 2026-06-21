const DEFAULT_SPEECH_RATE = 0.8;

const state = {
  allItems: [],
  sessionItems: [],
  retryItems: [],
  currentIndex: 0,
  currentItem: null,
  bankOpen: false,
  voices: [],
  speechRate: Number(localStorage.getItem("reviewSpeechRate") || DEFAULT_SPEECH_RATE),
};

const $ = (id) => document.getElementById(id);

async function api(path, options = {}) {
  const response = await fetch(path, {
    headers: { "Content-Type": "application/json" },
    ...options,
  });
  const payload = await response.json();
  if (!response.ok || payload.ok === false) {
    throw new Error(payload.error || "请求失败");
  }
  return payload;
}

function showToast(message) {
  const toast = $("toast");
  toast.textContent = message;
  toast.classList.remove("hidden");
  window.clearTimeout(showToast.timer);
  showToast.timer = window.setTimeout(() => toast.classList.add("hidden"), 2200);
}

function speechSupported() {
  return "speechSynthesis" in window && "SpeechSynthesisUtterance" in window;
}

function loadVoices() {
  if (!speechSupported()) {
    updateVoiceButtons();
    return;
  }
  state.voices = window.speechSynthesis.getVoices();
  updateVoiceButtons();
}

function chooseEnglishVoice() {
  const voices = state.voices.length ? state.voices : window.speechSynthesis.getVoices();
  const english = voices.filter((voice) => /^en[-_]/i.test(voice.lang || ""));
  if (!english.length) return null;

  // Prefer high-quality / neural voices, then known-good macOS voices.
  const priorities = [
    /jenny|aria|guy|natural|online|premium|enhanced|neural/i,
    /samantha|victoria|alex|allison|kate|fred/i,
    /google us english|google uk english/i,
    /microsoft (david|zira|mark|susan|hazel|george)/i,
  ];
  for (const pattern of priorities) {
    const match = english.find((voice) => pattern.test(voice.name));
    if (match) return match;
  }

  // Fallback to explicit locale: en-US / en-GB.
  const us = english.find((voice) => /^en[-_]us$/i.test(voice.lang));
  const gb = english.find((voice) => /^en[-_]gb$/i.test(voice.lang));
  return us || gb || english[0];
}

function updateVoiceButtons() {
  const supported = speechSupported();
  const hasVoice = supported && Boolean(chooseEnglishVoice());
  const canSpeakSentence = Boolean(state.currentItem?.sentence);
  $("speakWordBtn").disabled = !supported || !hasVoice || !state.currentItem;
  $("speakSentenceBtn").disabled = !supported || !hasVoice || !canSpeakSentence;
  $("voiceStatus").textContent = supported && !hasVoice ? "未找到英文语音" : "";
}

function getWordAudioText(item) {
  if (!item) return "";
  if (item.normalized_word === "toasting" && /tasting/i.test(item.sentence || "")) {
    return "tasting";
  }
  return item.word || "";
}

function clearSpeakingState() {
  $("speakWordBtn").classList.remove("speaking");
  $("speakSentenceBtn").classList.remove("speaking");
  $("voiceStatus").textContent = "";
}

function speakEnglish(text, mode) {
  if (!speechSupported()) {
    showToast("这个浏览器不支持读音");
    return;
  }
  const clean = String(text || "").trim();
  if (!clean) {
    showToast("没有可播放的英文");
    return;
  }
  const voice = chooseEnglishVoice();
  if (!voice) {
    showToast("没有找到英文语音");
    return;
  }

  clearSpeakingState();
  window.speechSynthesis.cancel();
  const utterance = new SpeechSynthesisUtterance(clean);
  utterance.voice = voice;
  utterance.lang = voice.lang || "en-US";
  utterance.rate = state.speechRate;
  utterance.pitch = 1;

  const button = mode === "word" ? $("speakWordBtn") : $("speakSentenceBtn");
  button.classList.add("speaking");
  $("voiceStatus").textContent = mode === "word" ? "正在读单词" : "正在读原句";
  utterance.onend = utterance.onerror = () => {
    clearSpeakingState();
  };
  window.speechSynthesis.speak(utterance);
}

function setStats(stats) {
  $("dueCount").textContent = stats.due ?? 0;
  $("totalCount").textContent = stats.total ?? 0;
  $("learnedCount").textContent = stats.learned ?? 0;
  $("checkCount").textContent = stats.needs_review ?? 0;
  $("todayLabel").textContent = new Date().toLocaleDateString("zh-CN", {
    month: "long",
    day: "numeric",
    weekday: "long",
  });
}

async function loadEverything(keepIndex = false) {
  const statePayload = await api("/api/state");
  state.allItems = statePayload.items || [];
  setStats(statePayload.stats || {});

  const session = await api("/api/session?limit=12");
  state.sessionItems = session.items || [];
  state.retryItems = [];
  if (!keepIndex) {
    state.currentIndex = 0;
  }
  if (state.currentIndex >= state.sessionItems.length) {
    state.currentIndex = Math.max(0, state.sessionItems.length - 1);
  }
  renderQueue();
  renderBank();
  renderCurrent();
}

function renderQueue() {
  const retryText = state.retryItems.length ? ` · 错词 ${state.retryItems.length}` : "";
  $("queueProgress").textContent = `${Math.min(state.currentIndex + 1, state.sessionItems.length)} / ${state.sessionItems.length}${retryText}`;
  const list = $("queueList");
  list.innerHTML = "";
  state.sessionItems.forEach((item, index) => {
    const li = document.createElement("li");
    li.className = index === state.currentIndex ? "current" : "";
    const label = item.__retry ? "错词复盘" : shortEpisode(item.episode);
    li.innerHTML = `<span>${escapeHtml(item.word)}</span><small>${escapeHtml(label)}</small>`;
    li.addEventListener("click", () => {
      state.currentIndex = index;
      renderQueue();
      renderCurrent();
    });
    list.appendChild(li);
  });
}

function shortEpisode(text) {
  return String(text || "").trim() || "-";
}

function renderCurrent() {
  hideReveals();
  if (!state.sessionItems.length) {
    state.currentItem = null;
    $("sessionTitle").textContent = "今天没有到期词";
    $("sourceLabel").textContent = "完成";
    $("wordText").textContent = "完成";
    $("questionText").textContent = "可以从词库里抽查，或扫描新材料。";
    $("itemNo").textContent = "No.";
    $("confidenceChip").textContent = "done";
    $("episodeText").textContent = "-";
    $("speakerText").textContent = "-";
    $("pageText").textContent = "-";
    setImage(null);
    updateVoiceButtons();
    return;
  }

  const item = state.sessionItems[state.currentIndex];
  state.currentItem = item;
  const isRetry = Boolean(item.__retry);
  $("sessionTitle").textContent = isRetry ? "错词小复盘" : "先从词进入故事";
  $("sourceLabel").textContent = isRetry ? `今天再见一次 · ${item.episode || "Story"}` : item.episode || "Story";
  $("wordText").textContent = item.word;
  $("questionText").textContent = isRetry
    ? `${item.word} 再猜一次：它在这个故事里是什么意思？`
    : item.question || `${item.word} 在这个故事里是什么意思？`;
  $("itemNo").textContent = `No. ${item.no || "-"}`;
  $("confidenceChip").textContent = isRetry ? "再来一次" : item.needs_review ? "待补充" : "已校对";
  $("episodeText").textContent = item.episode || "-";
  $("speakerText").textContent = item.speaker || "-";
  $("pageText").textContent = item.page ? `第 ${item.page} 页` : "-";
  $("hintBox").textContent = item.scene_hint || `想一想：${item.word} 在这段剧情里是在说什么？`;
  $("sentenceBox").textContent = item.sentence
    ? `${item.speaker ? item.speaker + ": " : ""}${item.sentence}`
    : "没有匹配到原句。";
  $("answerText").textContent = item.story_answer || "待补充";
  $("guideText").textContent = (item.guide && item.guide[2]) || "只猜目标词，不翻译整句。";
  setImage(item.image_path);
  updateVoiceButtons();
  renderQueue();
}

function hideReveals() {
  $("hintBox").classList.add("hidden");
  $("sentenceBox").classList.add("hidden");
  $("answerBox").classList.add("hidden");
  $("ratingRow").classList.add("hidden");
}

function setImage(path) {
  const img = $("storyImage");
  const fallback = $("imageFallback");
  if (path) {
    img.src = `/${path}`;
    img.classList.remove("hidden");
    fallback.classList.add("hidden");
  } else {
    img.removeAttribute("src");
    img.classList.add("hidden");
    fallback.classList.remove("hidden");
  }
}

function renderBank() {
  const query = ($("searchInput").value || "").trim().toLowerCase();
  const list = $("bankList");
  list.innerHTML = "";
  const filtered = state.allItems.filter((item) => {
    const haystack = `${item.word} ${item.story_answer} ${item.episode} ${item.scene_hint}`.toLowerCase();
    return !query || haystack.includes(query);
  });

  filtered.forEach((item) => {
    const card = document.createElement("article");
    card.className = "bank-card";
    const due = item.progress?.due || "";
    card.innerHTML = `
      <header>
        <strong>${escapeHtml(item.word)}</strong>
        <small>${escapeHtml(item.needs_review ? "待补充" : "已校对")}</small>
      </header>
      <p>${escapeHtml(item.story_answer || "待补充")}</p>
      <small>${escapeHtml(shortEpisode(item.episode))} · 下次 ${escapeHtml(due)}</small>
    `;
    card.addEventListener("click", () => practiceSingle(item));
    list.appendChild(card);
  });
}

function practiceSingle(item) {
  state.bankOpen = false;
  $("bankView").classList.add("hidden");
  $("reviewView").classList.remove("hidden");
  state.retryItems = [];
  state.sessionItems = [item];
  state.currentIndex = 0;
  renderQueue();
  renderCurrent();
}

function escapeHtml(value) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#039;");
}

async function rateCurrent(rating) {
  const item = state.currentItem;
  if (!item) return;
  const isRetry = Boolean(item.__retry);
  setRatingDisabled(true);
  try {
    const result = await api("/api/review", {
      method: "POST",
      body: JSON.stringify({ item_id: item.id, rating, retry_done: rating === "again" && isRetry }),
    });
    setStats(result.stats || {});
    if (result.progress) {
      const saved = state.allItems.find((candidate) => candidate.id === item.id);
      if (saved) saved.progress = result.progress;
    }
    if (rating === "again" && !isRetry && !state.retryItems.some((candidate) => candidate.id === item.id)) {
      state.retryItems.push({ ...item, __retry: true });
    }
    showToast(nextDueText(rating, result.next_due, isRetry, result.interval_days));
    state.sessionItems.splice(state.currentIndex, 1);
    if (state.currentIndex >= state.sessionItems.length) {
      state.currentIndex = Math.max(0, state.sessionItems.length - 1);
    }
    if (!state.sessionItems.length && state.retryItems.length) {
      state.sessionItems = state.retryItems.splice(0);
      state.currentIndex = 0;
      showToast("进入错词小复盘");
    } else if (!state.sessionItems.length) {
      await loadEverything();
      return;
    }
    renderQueue();
    renderBank();
    renderCurrent();
  } catch (error) {
    showToast(error.message);
  } finally {
    setRatingDisabled(false);
  }
}

function nextDueText(rating, due, isRetry = false, intervalDays = null) {
  const label = {
    again: isRetry ? "今天先放下，明天再见" : "本轮最后再来一次",
    hard: "明天再练",
    good: "按记忆曲线安排",
    easy: "跳到更远复习点",
  }[rating];
  if (rating === "again" && !isRetry) return label;
  const interval = Number.isInteger(intervalDays) && intervalDays > 0 ? ` · ${intervalDays} 天后` : "";
  return `${label}${interval}：${due}`;
}

function setRatingDisabled(disabled) {
  document.querySelectorAll(".rating").forEach((button) => {
    button.disabled = disabled;
  });
}

async function scanMaterials() {
  $("scanBtn").disabled = true;
  $("scanBtn").textContent = "扫描中";
  try {
    const result = await api("/api/scan", { method: "POST", body: "{}" });
    showToast(`已生成 ${result.stats.items} 张词卡`);
    await loadEverything();
  } catch (error) {
    showToast(error.message);
  } finally {
    $("scanBtn").disabled = false;
    $("scanBtn").textContent = "扫描材料";
  }
}

async function resetProgress() {
  if (!window.confirm("重置后，所有词都会重新进入今日复习。")) return;
  await api("/api/reset-progress", { method: "POST", body: "{}" });
  showToast("进度已重置");
  await loadEverything();
}

function openEditor() {
  if (!state.currentItem) return;
  $("editAnswer").value = state.currentItem.story_answer || "";
  $("editHint").value = state.currentItem.scene_hint || "";
  $("editDialog").showModal();
}

async function saveEdit() {
  if (!state.currentItem) return;
  const updated = await api("/api/item", {
    method: "POST",
    body: JSON.stringify({
      id: state.currentItem.id,
      story_answer: $("editAnswer").value,
      scene_hint: $("editHint").value,
    }),
  });
  Object.assign(state.currentItem, updated);
  $("editDialog").close();
  showToast("已保存");
  await loadEverything(true);
}

function openManualDialog() {
  $("manualWord").value = "";
  $("manualAnswer").value = "";
  $("manualHint").value = "";
  $("manualSentence").value = "";
  $("manualEpisode").value = "";
  $("manualSpeaker").value = "";
  $("manualDialog").showModal();
  $("manualWord").focus();
}

async function saveManualItem() {
  const word = $("manualWord").value.trim();
  if (!word) {
    showToast("先填单词");
    $("manualWord").focus();
    return;
  }
  const payload = {
    word,
    story_answer: $("manualAnswer").value.trim(),
    scene_hint: $("manualHint").value.trim(),
    sentence: $("manualSentence").value.trim(),
    episode: $("manualEpisode").value.trim(),
    speaker: $("manualSpeaker").value.trim(),
  };
  try {
    const result = await api("/api/manual-item", {
      method: "POST",
      body: JSON.stringify(payload),
    });
    $("manualDialog").close();
    showToast(`已加入：${result.item.word}`);
    await loadEverything();
  } catch (error) {
    showToast(error.message);
  }
}

function initRateSlider() {
  const slider = $("rateSlider");
  const value = $("rateValue");
  if (!slider || !value) return;
  slider.value = state.speechRate;
  value.textContent = `${state.speechRate.toFixed(2)}x`;
  slider.addEventListener("input", () => {
    state.speechRate = Number(slider.value);
    value.textContent = `${state.speechRate.toFixed(2)}x`;
    localStorage.setItem("reviewSpeechRate", String(state.speechRate));
  });
}

function bindEvents() {
  if (speechSupported()) {
    loadVoices();
    window.speechSynthesis.onvoiceschanged = loadVoices;
  } else {
    updateVoiceButtons();
  }
  initRateSlider();
  $("speakWordBtn").addEventListener("click", () => speakEnglish(getWordAudioText(state.currentItem), "word"));
  $("speakSentenceBtn").addEventListener("click", () => speakEnglish(state.currentItem?.sentence || "", "sentence"));
  $("hintBtn").addEventListener("click", () => $("hintBox").classList.toggle("hidden"));
  $("sentenceBtn").addEventListener("click", () => $("sentenceBox").classList.toggle("hidden"));
  $("answerBtn").addEventListener("click", () => {
    $("answerBox").classList.remove("hidden");
    $("ratingRow").classList.remove("hidden");
  });
  document.querySelectorAll(".rating").forEach((button) => {
    button.addEventListener("click", () => rateCurrent(button.dataset.rating));
  });
  $("scanBtn").addEventListener("click", scanMaterials);
  $("manualBtn").addEventListener("click", openManualDialog);
  $("resetBtn").addEventListener("click", resetProgress);
  $("editBtn").addEventListener("click", openEditor);
  $("saveEditBtn").addEventListener("click", saveEdit);
  $("saveManualBtn").addEventListener("click", saveManualItem);
  $("searchInput").addEventListener("input", renderBank);
  $("bankToggle").addEventListener("click", () => {
    state.bankOpen = !state.bankOpen;
    $("bankView").classList.toggle("hidden", !state.bankOpen);
    $("reviewView").classList.toggle("hidden", state.bankOpen);
    $("bankToggle").textContent = state.bankOpen ? "复习" : "词库";
  });
}

bindEvents();
loadEverything().catch((error) => {
  showToast(error.message);
  $("questionText").textContent = "读取失败，请先检查服务窗口。";
});
