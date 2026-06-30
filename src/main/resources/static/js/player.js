/* === Music Player Engine ===
 * Global singleton player with persistent bottom bar.
 * Uses Web Audio API for playback with backend audio streaming.
 */

const Player = (function() {
    'use strict';

    let audioContext = null;
    let audioElement = null;
    let sourceNode = null;
    let gainNode = null;
    let analyserNode = null;

    let currentSong = null;
    let queue = [];
    let queueIndex = -1;
    let isPlaying = false;
    let isLocalFile = false; // tracks if currently playing a local file
    let volume = localStorage.getItem('playerVolume') !== null
        ? parseFloat(localStorage.getItem('playerVolume')) : 0.7;
    let progressInterval = null;
    let eqAnimationId = null;
    let eqCanvas = null;
    let eqCtx = null;

    // DOM cache
    let barEl = null;
    let coverEl = null;
    let titleEl = null;
    let artistEl = null;
    let playBtn = null;
    let prevBtn = null;
    let nextBtn = null;
    let progressEl = null;
    let progressFill = null;
    let currentTimeEl = null;
    let durationEl = null;
    let volumeEl = null;
    let volumeSlider = null;

    // === Public API ===

    function init() {
        createPlayerBar();
        cacheDOMElements();
        // Load queue from session
        const saved = sessionStorage.getItem('playerQueue');
        if (saved) {
            try {
                const data = JSON.parse(saved);
                queue = data.queue || [];
                queueIndex = data.index || 0;
                if (queue.length > 0 && queue[queueIndex]) {
                    currentSong = queue[queueIndex];
                    updateUIForSong(currentSong);
                }
            } catch (e) {}
        }
    }

    function playSong(song) {
        if (!song || !song.id) return;
        // Add to queue if not already
        const existingIdx = queue.findIndex(s => s.id === song.id);
        if (existingIdx >= 0) {
            queueIndex = existingIdx;
        } else {
            queue.push(song);
            queueIndex = queue.length - 1;
        }
        currentSong = song;
        saveQueue();
        updateUIForSong(song);
        actuallyPlay(song);
    }

    function playQueue(index) {
        if (index < 0 || index >= queue.length) return;
        queueIndex = index;
        currentSong = queue[index];
        updateUIForSong(currentSong);
        actuallyPlay(currentSong);
    }

    function addToQueue(song) {
        if (!song || !song.id) return;
        if (!queue.find(s => s.id === song.id)) {
            queue.push(song);
            saveQueue();
            showToast('Added to queue');
        }
    }

    /**
     * Play a local file (drag & drop). Creates a virtual song Object URL.
     */
    function playLocalFile(file) {
        const url = URL.createObjectURL(file);
        const ext = file.name.split('.').pop().toLowerCase();
        const isVideo = ['mp4', 'webm', 'avi', 'mov', 'mkv', 'm4v'].includes(ext);
        const virtualSong = {
            id: 'local_' + Date.now() + '_' + Math.random().toString(36).slice(2, 6),
            title: file.name.replace(/\.[^.]+$/, ''),
            artist: isVideo ? 'Video File' : 'Local Audio',
            coverUrl: isVideo ? '/images/default-cover.svg' : '/images/default-cover.svg',
            duration: '0:00',
            genre: ext.toUpperCase(),
            _localUrl: url,
            _isLocal: true,
            _fileName: file.name,
            _fileSize: file.size,
            _isVideo: isVideo
        };

        // Add to queue
        const existingIdx = queue.findIndex(s => s.id === virtualSong.id);
        if (existingIdx >= 0) {
            queueIndex = existingIdx;
        } else {
            queue.push(virtualSong);
            queueIndex = queue.length - 1;
        }
        currentSong = virtualSong;
        isLocalFile = true;
        updateUIForSong(virtualSong);
        actuallyPlay(virtualSong);

        // Notify drag-play page if listener registered
        if (typeof onLocalFilePlay === 'function') {
            onLocalFilePlay(virtualSong, file);
        }
    }

    // Callback for drag-play page
    let onLocalFilePlay = null;
    function setOnLocalFilePlay(cb) { onLocalFilePlay = cb; }

    function togglePlay() {
        if (!currentSong) {
            // Auto-play from queue
            if (queue.length > 0) {
                playQueue(0);
            }
            return;
        }
        if (audioElement) {
            if (audioElement.paused) {
                audioElement.play().catch(e => console.warn('Play failed:', e));
                isPlaying = true;
                updatePlayButton(true);
                startProgressTracking();
                startEqualizer();
            } else {
                audioElement.pause();
                isPlaying = false;
                updatePlayButton(false);
                stopProgressTracking();
                stopEqualizer();
            }
        }
    }

    function nextTrack() {
        if (queue.length === 0) return;
        queueIndex = (queueIndex + 1) % queue.length;
        playQueue(queueIndex);
    }

    function prevTrack() {
        if (queue.length === 0) return;
        // If more than 3 seconds in, restart current
        if (audioElement && audioElement.currentTime > 3) {
            audioElement.currentTime = 0;
            return;
        }
        queueIndex = (queueIndex - 1 + queue.length) % queue.length;
        playQueue(queueIndex);
    }

    function setVolume(val) {
        volume = Math.max(0, Math.min(1, val));
        localStorage.setItem('playerVolume', volume);
        if (gainNode) gainNode.gain.value = volume;
        if (volumeSlider) volumeSlider.value = volume;
        if (volumeEl) {
            const pct = Math.round(volume * 100);
            volumeEl.textContent = pct;
        }
    }

    function seek(time) {
        if (audioElement) {
            audioElement.currentTime = time;
        }
    }

    function getCurrentSong() { return currentSong; }
    function getQueue() { return queue; }
    function getQueueIndex() { return queueIndex; }
    function isCurrentlyPlaying() { return isPlaying; }
    function getCurrentTime() { return audioElement ? audioElement.currentTime : 0; }
    function getDuration() { return audioElement ? audioElement.duration : 0; }

    // === Internal ===

    function createPlayerBar() {
        if (document.getElementById('player-bar')) return;

        barEl = document.createElement('div');
        barEl.id = 'player-bar';
        barEl.className = 'player-bar';
        barEl.innerHTML = `
            <div class="player-left">
                <div class="player-cover-wrapper">
                    <canvas id="player-eq-canvas" class="player-eq-canvas" width="40" height="40"></canvas>
                    <img id="player-cover" class="player-cover" src="/images/default-cover.svg" alt="">
                </div>
                <div class="player-song-info">
                    <div id="player-title" class="player-title">No song playing</div>
                    <div id="player-artist" class="player-artist">Select a song to play</div>
                </div>
            </div>
            <div class="player-center">
                <div class="player-controls">
                    <button id="player-prev" class="player-btn" title="Previous">
                        <i class="bi bi-skip-start-fill"></i>
                    </button>
                    <button id="player-play" class="player-btn player-btn-play" title="Play">
                        <i class="bi bi-play-fill"></i>
                    </button>
                    <button id="player-next" class="player-btn" title="Next">
                        <i class="bi bi-skip-end-fill"></i>
                    </button>
                </div>
                <div class="player-progress">
                    <span id="player-current-time" class="player-time">0:00</span>
                    <div id="player-progress-bar" class="player-progress-bar">
                        <div id="player-progress-fill" class="player-progress-fill" style="width:0%"></div>
                    </div>
                    <span id="player-duration" class="player-time">0:00</span>
                </div>
            </div>
            <div class="player-right">
                <button id="player-queue-btn" class="player-btn" title="Queue">
                    <i class="bi bi-list-ol"></i>
                    <span id="queue-count" class="queue-badge">0</span>
                </button>
                <div class="player-volume">
                    <i class="bi bi-volume-up-fill player-volume-icon"></i>
                    <input type="range" id="player-volume" class="player-volume-slider" min="0" max="1" step="0.01" value="${volume}">
                    <span id="player-volume-label" class="player-volume-label">${Math.round(volume * 100)}</span>
                </div>
            </div>
        `;
        document.body.appendChild(barEl);

        // Add padding to body for fixed bar
        document.body.style.paddingBottom = '76px';
    }

    function cacheDOMElements() {
        coverEl = document.getElementById('player-cover');
        titleEl = document.getElementById('player-title');
        artistEl = document.getElementById('player-artist');
        playBtn = document.getElementById('player-play');
        prevBtn = document.getElementById('player-prev');
        nextBtn = document.getElementById('player-next');
        progressEl = document.getElementById('player-progress-bar');
        progressFill = document.getElementById('player-progress-fill');
        currentTimeEl = document.getElementById('player-current-time');
        durationEl = document.getElementById('player-duration');
        volumeSlider = document.getElementById('player-volume');
        volumeEl = document.getElementById('player-volume-label');
        eqCanvas = document.getElementById('player-eq-canvas');
        eqCtx = eqCanvas ? eqCanvas.getContext('2d') : null;

        // Bind events
        if (playBtn) playBtn.addEventListener('click', togglePlay);
        if (prevBtn) prevBtn.addEventListener('click', prevTrack);
        if (nextBtn) nextBtn.addEventListener('click', nextTrack);
        if (progressEl) {
            progressEl.addEventListener('click', function(e) {
                const rect = this.getBoundingClientRect();
                const pct = (e.clientX - rect.left) / rect.width;
                seek(pct * getDuration());
            });
        }
        if (volumeSlider) {
            volumeSlider.addEventListener('input', function() {
                setVolume(parseFloat(this.value));
            });
        }
        // Keyboard shortcuts
        document.addEventListener('keydown', function(e) {
            if (e.target.tagName === 'INPUT' || e.target.tagName === 'TEXTAREA') return;
            if (e.code === 'Space') { e.preventDefault(); togglePlay(); }
            if (e.code === 'ArrowRight') { e.preventDefault(); nextTrack(); }
            if (e.code === 'ArrowLeft') { e.preventDefault(); prevTrack(); }
        });
    }

    function updateUIForSong(song) {
        if (!song) return;
        if (coverEl) coverEl.src = song.coverUrl || '/images/default-cover.svg';
        if (titleEl) titleEl.textContent = song.title || 'Unknown';
        if (artistEl) artistEl.textContent = song.artist || 'Unknown';
        if (durationEl) durationEl.textContent = formatTime(song.duration ? parseDuration(song.duration) : 0);
        if (currentTimeEl) currentTimeEl.textContent = '0:00';
        if (progressFill) progressFill.style.width = '0%';
        barEl.classList.add('player-active');

        // Update queue count badge
        const badge = document.getElementById('queue-count');
        if (badge) badge.textContent = queue.length;
    }

    function actuallyPlay(song) {
        stopCurrentAudio();

        // Ensure AudioContext
        if (!audioContext) {
            audioContext = new (window.AudioContext || window.webkitAudioContext)();
        }
        if (audioContext.state === 'suspended') {
            audioContext.resume();
        }

        // Determine audio source URL
        const audioUrl = song._isLocal ? song._localUrl : `/api/audio/${song.id}`;

        // Create HTML5 audio element
        audioElement = new Audio(audioUrl);
        audioElement.crossOrigin = 'anonymous';
        audioElement.volume = 1.0; // controlled by gainNode

        // Connect to Web Audio API for EQ visualization
        try {
            sourceNode = audioContext.createMediaElementSource(audioElement);
            gainNode = audioContext.createGain();
            gainNode.gain.value = volume;
            analyserNode = audioContext.createAnalyser();
            analyserNode.fftSize = 64;

            sourceNode.connect(gainNode);
            gainNode.connect(analyserNode);
            analyserNode.connect(audioContext.destination);
        } catch (e) {
            // Fallback: play without visualization
            console.warn('Web Audio connection failed, playing directly:', e);
        }

        // Events
        audioElement.addEventListener('loadedmetadata', function() {
            if (durationEl) durationEl.textContent = formatTime(audioElement.duration);
            // Update the virtual song's duration
            if (song._isLocal) {
                song.duration = formatTime(audioElement.duration);
            }
        });
        audioElement.addEventListener('ended', function() {
            // Clean up local file blob URL when done
            if (song._isLocal && song._localUrl) {
                URL.revokeObjectURL(song._localUrl);
            }
            isLocalFile = false;
            nextTrack();
        });
        audioElement.addEventListener('error', function(e) {
            if (song._isLocal) {
                console.warn('Local file playback failed:', e.message);
                if (window.showToast) showToast('Failed to play local file', 'error');
                return;
            }
            // Fallback: generate tone with Web Audio API directly
            console.warn('Audio file playback failed, using Web Audio tone generator');
            handlePlaybackFallback(song);
        });

        audioElement.play().then(() => {
            isPlaying = true;
            updatePlayButton(true);
            startProgressTracking();
            startEqualizer();
        }).catch(e => {
            if (!song._isLocal) {
                console.warn('Play failed, using fallback:', e.message);
                handlePlaybackFallback(song);
            } else {
                console.warn('Local file auto-play blocked:', e.message);
            }
        });

        // Record listen (only for platform songs)
        if (!song._isLocal && window.apiFetch) {
            apiFetch(`/api/recommendations/listen/${song.id}`, { method: 'POST' }).catch(() => {});
        }
    }

    function handlePlaybackFallback(song) {
        // Use OscillatorNode to generate tones when audio file unavailable
        stopCurrentAudio();
        audioElement = null;

        if (!audioContext) {
            audioContext = new (window.AudioContext || window.webkitAudioContext)();
        }

        const now = audioContext.currentTime;
        const baseFreq = 220 + (song.id % 24) * 10;
        const duration = 8;

        // Create a simple melody
        for (let note = 0; note < 4; note++) {
            const freq = baseFreq * [1.0, 1.25, 1.5, 1.25][note % 4];
            const startTime = now + note * 2;
            const osc = audioContext.createOscillator();
            const gain = audioContext.createGain();
            osc.type = 'sine';
            osc.frequency.setValueAtTime(freq, startTime);
            gain.gain.setValueAtTime(0, startTime);
            gain.gain.linearRampToValueAtTime(volume * 0.3, startTime + 0.1);
            gain.gain.linearRampToValueAtTime(0, startTime + 1.8);

            if (analyserNode) {
                osc.connect(gain);
                gain.connect(analyserNode);
            } else {
                osc.connect(gain);
                gain.connect(audioContext.destination);
            }
            osc.start(startTime);
            osc.stop(startTime + 2);
        }

        isPlaying = true;
        updatePlayButton(true);
        startProgressTracking(duration);
        startEqualizer();

        // Auto-stop after fallback duration
        setTimeout(() => {
            if (isPlaying) {
                isPlaying = false;
                updatePlayButton(false);
                stopProgressTracking();
                stopEqualizer();
            }
        }, duration * 1000);
    }

    function stopCurrentAudio() {
        if (audioElement) {
            audioElement.pause();
            audioElement.src = '';
            audioElement = null;
        }
        // Source node can't be reused once disconnected
        sourceNode = null;
        isPlaying = false;
        updatePlayButton(false);
        stopProgressTracking();
        stopEqualizer();
    }

    function updatePlayButton(playing) {
        if (!playBtn) return;
        const icon = playBtn.querySelector('i');
        if (icon) {
            icon.className = playing ? 'bi bi-pause-fill' : 'bi bi-play-fill';
        }
        playBtn.title = playing ? 'Pause' : 'Play';
    }

    function startProgressTracking(duration) {
        stopProgressTracking();
        progressInterval = setInterval(() => {
            if (audioElement && !audioElement.paused) {
                const current = audioElement.currentTime;
                const dur = audioElement.duration || 1;
                if (currentTimeEl) currentTimeEl.textContent = formatTime(current);
                if (progressFill) progressFill.style.width = (current / dur * 100) + '%';
            }
        }, 250);
    }

    function stopProgressTracking() {
        if (progressInterval) {
            clearInterval(progressInterval);
            progressInterval = null;
        }
    }

    function startEqualizer() {
        stopEqualizer();
        if (!analyserNode || !eqCtx || !eqCanvas) return;

        const bufferLength = analyserNode.frequencyBinCount;
        const dataArray = new Uint8Array(bufferLength);

        function draw() {
            eqAnimationId = requestAnimationFrame(draw);
            analyserNode.getByteFrequencyData(dataArray);

            eqCtx.clearRect(0, 0, 40, 40);
            const barWidth = 40 / bufferLength * 2;

            for (let i = 0; i < bufferLength; i++) {
                const barHeight = (dataArray[i] / 255) * 36;
                const x = i * barWidth + 1;
                const y = 40 - barHeight;
                const hue = 140 + (i / bufferLength) * 20;
                eqCtx.fillStyle = `hsl(${hue}, 80%, 55%)`;
                eqCtx.fillRect(x, y, Math.max(1, barWidth - 1), barHeight);
            }
        }
        draw();
    }

    function stopEqualizer() {
        if (eqAnimationId) {
            cancelAnimationFrame(eqAnimationId);
            eqAnimationId = null;
        }
        // Clear canvas
        if (eqCtx && eqCanvas) {
            eqCtx.clearRect(0, 0, 40, 40);
            eqCtx.fillStyle = 'rgba(29, 185, 84, 0.15)';
            eqCtx.fillRect(0, 0, 40, 40);
        }
    }

    function saveQueue() {
        sessionStorage.setItem('playerQueue', JSON.stringify({
            queue: queue.slice(-50), // keep last 50
            index: queueIndex >= 0 ? (queueIndex % 50) : -1
        }));
    }

    function parseDuration(dur) {
        if (!dur) return 0;
        const parts = dur.split(':');
        if (parts.length === 2) return parseInt(parts[0]) * 60 + parseInt(parts[1]);
        return parseInt(dur) || 0;
    }

    function formatTime(sec) {
        if (!sec || isNaN(sec)) return '0:00';
        const m = Math.floor(sec / 60);
        const s = Math.floor(sec % 60);
        return `${m}:${s.toString().padStart(2, '0')}`;
    }

    // Initialize on DOM ready if not already
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }

    return {
        init,
        playSong,
        playLocalFile,
        setOnLocalFilePlay,
        playQueue,
        addToQueue,
        togglePlay,
        nextTrack,
        prevTrack,
        setVolume,
        seek,
        getCurrentSong,
        getQueue,
        getQueueIndex,
        isCurrentlyPlaying,
        getCurrentTime,
        getDuration,
        getAudioContext: function() { return audioContext; },
        getAnalyserNode: function() { return analyserNode; },
        isLocalFile: function() { return isLocalFile; },
        // alias
        play: playSong
    };
})();
