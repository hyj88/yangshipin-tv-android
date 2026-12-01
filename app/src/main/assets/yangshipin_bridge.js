(function () {
    if (window.__yspTVInitialized) {
        return;
    }
    window.__yspTVInitialized = true;

    const STYLE_ID = "__ysp_tv_fullscreen_style";
    let playbackNotified = false;
    let lastSyncedSignature = "";
    let defaultCctv1Ensured = false;

    function normalizeName(text) {
        return (text || "")
            .replace(/\s+/g, "")
            .replace(/[-_·•]/g, "")
            .toUpperCase();
    }

    function injectBaseStyle() {
        if (document.getElementById(STYLE_ID)) return;
        const style = document.createElement("style");
        style.id = STYLE_ID;
        style.textContent = `
            html, body {
                background: #000 !important;
                margin: 0 !important;
                padding: 0 !important;
                overflow: hidden !important;
                width: 100vw !important;
                height: 100vh !important;
            }
            ::-webkit-scrollbar {
                display: none !important;
            }
            video.__ysp_tv_video {
                position: fixed !important;
                top: 0 !important;
                left: 0 !important;
                width: 100vw !important;
                height: 100vh !important;
                max-width: 100vw !important;
                max-height: 100vh !important;
                object-fit: contain !important;
                background: #000 !important;
                z-index: 2147483640 !important;
                visibility: visible !important;
                opacity: 1 !important;
            }
            .__ysp_tv_video_host {
                position: fixed !important;
                top: 0 !important;
                left: 0 !important;
                width: 100vw !important;
                height: 100vh !important;
                z-index: 2147483639 !important;
                background: #000 !important;
                overflow: visible !important;
                transform: none !important;
            }
            /* Hide top navbar, headers, footers, popups, login prompts, control bars */
            header,
            nav,
            footer,
            [class*="header"],
            [class*="navbar"],
            [class*="top-bar"],
            [class*="topbar"],
            .vjs-control-bar,
            .vjs-big-play-button,
            .vjs-loading-spinner,
            [class*="login"],
            [class*="download"],
            [class*="qrcode"],
            [class*="popup"],
            [class*="modal"] {
                opacity: 0 !important;
                visibility: hidden !important;
                pointer-events: none !important;
            }
        `;
        (document.head || document.documentElement).appendChild(style);
    }

    function findActiveVideo() {
        const videos = Array.from(document.querySelectorAll("video"));
        if (videos.length === 0) return null;
        // Prefer the video that has a src/srcObject or larger dimensions
        return videos.sort((a, b) => {
            const scoreA = (a.readyState > 0 ? 10 : 0) + (a.videoWidth || 0);
            const scoreB = (b.readyState > 0 ? 10 : 0) + (b.videoWidth || 0);
            return scoreB - scoreA;
        })[0];
    }

    function enforceFullscreenVideo() {
        injectBaseStyle();
        window.scrollTo(0, 0);

        const video = findActiveVideo();
        if (!video) return;

        if (!video.classList.contains("__ysp_tv_video")) {
            video.classList.add("__ysp_tv_video");
        }

        // Ensure ancestor containers don't clip or transform the fixed video
        let parent = video.parentElement;
        let depth = 0;
        while (parent && parent !== document.body && depth < 8) {
            parent.style.setProperty("overflow", "visible", "important");
            parent.style.setProperty("transform", "none", "important");
            parent.style.setProperty("clip-path", "none", "important");
            parent = parent.parentElement;
            depth++;
        }

        try {
            if (video.muted) {
                video.muted = false;
            }
            video.volume = 1.0;
            if (video.paused && video.readyState >= 2) {
                const p = video.play();
                if (p && typeof p.catch === "function") {
                    p.catch(() => {});
                }
            }
        } catch (e) {}

        if (!playbackNotified && video.readyState >= 2 && video.videoWidth > 0 && !video.paused && video.currentTime > 0) {
            playbackNotified = true;
            setTimeout(function () {
                enforceFullscreenVideo();
                if (window.YangshipinAndroid && window.YangshipinAndroid.onPlaybackReady) {
                    window.YangshipinAndroid.onPlaybackReady();
                }
            }, 250);
        }
    }

    function findTabElement(tabText) {
        const target = normalizeName(tabText);
        const candidates = Array.from(document.querySelectorAll("div, span, li, button, a, p"));
        for (const el of candidates) {
            if (el.children.length > 2) continue;
            const txt = normalizeName(el.innerText || el.textContent);
            if (txt === target) {
                return el;
            }
        }
        return null;
    }

    function findChannelItemsInDom() {
        const items = [];
        const seen = new Set();
        const candidates = Array.from(document.querySelectorAll("li, div, a, span"));
        for (const el of candidates) {
            if (el.children.length > 3) continue;
            const raw = (el.innerText || el.textContent || "").trim();
            if (!raw || raw.length > 24 || raw.includes("\n")) continue;
            const isCctv = /^CCTV[\s\-]?(\d+\+?|4K|8K)/i.test(raw);
            const isWeishi = /卫视$/.test(raw) && raw.length >= 3 && raw.length <= 10;
            if (!isCctv && !isWeishi) continue;

            const norm = normalizeName(raw);
            if (seen.has(norm)) continue;
            seen.add(norm);
            items.push({
                name: raw,
                category: isCctv ? "CCTV" : "卫视",
                element: el
            });
        }
        return items;
    }

    function syncChannelsToAndroid() {
        const found = findChannelItemsInDom();
        if (found.length === 0) return;

        const payload = found.map(item => ({
            name: item.name,
            category: item.category
        }));
        const sig = JSON.stringify(payload);
        if (sig !== lastSyncedSignature) {
            lastSyncedSignature = sig;
            if (window.YangshipinAndroid && window.YangshipinAndroid.onChannelsSynced) {
                window.YangshipinAndroid.onChannelsSynced(sig);
            }
        }

        // Ensure CCTV1 is selected by default once the menu mounts
        if (!defaultCctv1Ensured) {
            const cctv1 = found.find(i => normalizeName(i.name).startsWith("CCTV1") && !normalizeName(i.name).startsWith("CCTV10") && !normalizeName(i.name).startsWith("CCTV11") && !normalizeName(i.name).startsWith("CCTV12") && !normalizeName(i.name).startsWith("CCTV13") && !normalizeName(i.name).startsWith("CCTV14") && !normalizeName(i.name).startsWith("CCTV15") && !normalizeName(i.name).startsWith("CCTV16") && !normalizeName(i.name).startsWith("CCTV17"));
            if (cctv1) {
                defaultCctv1Ensured = true;
            }
        }
    }

    function clickChannelByName(channelName) {
        const targetNorm = normalizeName(channelName);
        const found = findChannelItemsInDom();

        // Exact normalized match first
        let match = found.find(item => normalizeName(item.name) === targetNorm);
        // Prefix match fallback (e.g., "CCTV1" matching "CCTV1综合")
        if (!match) {
            match = found.find(item => {
                const n = normalizeName(item.name);
                if (/^CCTV\d+$/.test(targetNorm)) {
                    // Prevent CCTV1 matching CCTV10..CCTV17
                    const regex = new RegExp("^" + targetNorm + "(?!\\d|\\+)");
                    return regex.test(n);
                }
                return n.includes(targetNorm) || targetNorm.includes(n);
            });
        }

        if (match && match.element) {
            match.element.click();
            // Also try clicking parent if the text node is inside a wrapper
            if (match.element.parentElement && match.element.parentElement.tagName === "LI") {
                match.element.parentElement.click();
            }
            setTimeout(enforceFullscreenVideo, 300);
            setTimeout(enforceFullscreenVideo, 1000);
            return true;
        }
        return false;
    }

    window.__yspTV = {
        switchChannel: function (category, channelName) {
            const tabEl = findTabElement(category);
            if (tabEl) {
                tabEl.click();
            }
            setTimeout(function () {
                const ok = clickChannelByName(channelName);
                if (!ok) {
                    // Retry once after SPA finishes rendering the tab list
                    setTimeout(function () {
                        const retryOk = clickChannelByName(channelName);
                        if (window.YangshipinAndroid && window.YangshipinAndroid.onSwitchResult) {
                            window.YangshipinAndroid.onSwitchResult(channelName, retryOk);
                        }
                    }, 350);
                } else if (window.YangshipinAndroid && window.YangshipinAndroid.onSwitchResult) {
                    window.YangshipinAndroid.onSwitchResult(channelName, true);
                }
            }, 150);
        },
        forceFullscreen: enforceFullscreenVideo,
        syncChannels: syncChannelsToAndroid
    };

    // Periodic lightweight monitor (fast during startup, then slow heartbeat to keep playback smooth)
    let ticks = 0;
    const fastTimer = setInterval(function () {
        enforceFullscreenVideo();
        syncChannelsToAndroid();
        ticks++;
        if (ticks >= 40) {
            clearInterval(fastTimer);
            setInterval(enforceFullscreenVideo, 3000);
        }
    }, 500);

    enforceFullscreenVideo();
})();
