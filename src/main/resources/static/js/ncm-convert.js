// === NCM Converter - Professional Edition ===

let selectedFiles = [];
let isConverting = false;

function handleFileSelect(input) {
    selectedFiles = Array.from(input.files).filter(f => f.name.toLowerCase().endsWith('.ncm'));
    if (selectedFiles.length === 0) {
        showToast('Please select .ncm files only', 'warning');
        return;
    }
    updateFileList();
}

function handleDragOver(e) {
    e.preventDefault();
    e.currentTarget.classList.add('dragover');
}

function handleDragLeave(e) {
    e.currentTarget.classList.remove('dragover');
}

function handleDrop(e) {
    e.preventDefault();
    e.currentTarget.classList.remove('dragover');
    const files = Array.from(e.dataTransfer.files).filter(f => f.name.toLowerCase().endsWith('.ncm'));
    if (files.length === 0) {
        showToast('Please drop .ncm files only', 'warning');
        return;
    }
    selectedFiles = files;
    updateFileList();
    // Sync with input
    const dt = new DataTransfer();
    files.forEach(f => dt.items.add(f));
    document.getElementById('file-input').files = dt.files;
}

function updateFileList() {
    const section = document.getElementById('file-section');
    const list = document.getElementById('file-list');
    const info = document.getElementById('file-info');
    const btn = document.getElementById('convert-btn');

    if (selectedFiles.length === 0) {
        section.classList.add('d-none');
        btn.disabled = true;
        return;
    }

    section.classList.remove('d-none');
    info.textContent = `${selectedFiles.length} file(s) selected (${formatTotalSize()})`;
    btn.disabled = false;

    list.innerHTML = selectedFiles.map((f, i) => `
        <div class="convert-file-item" data-index="${i}">
            <div class="file-icon">🎵</div>
            <div class="file-info">
                <div class="file-name">${escapeHtml(f.name)}</div>
                <div class="file-size">${formatFileSize(f.size)}</div>
            </div>
            <div class="file-status">
                <span class="file-status-badge pending">Pending</span>
            </div>
            <button class="btn btn-sm btn-outline-secondary" onclick="removeFile(${i})" style="border-radius:50%;width:28px;height:28px;padding:0">
                <i class="bi bi-x"></i>
            </button>
        </div>
    `).join('');
}

function removeFile(index) {
    selectedFiles.splice(index, 1);
    updateFileList();
}

function clearFiles() {
    selectedFiles = [];
    document.getElementById('file-input').value = '';
    updateFileList();
}

function clearResults() {
    document.getElementById('convert-results-section').classList.add('d-none');
    document.getElementById('convert-results').innerHTML = '';
}

function formatFileSize(bytes) {
    if (bytes < 1024) return bytes + ' B';
    if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB';
    return (bytes / 1024 / 1024).toFixed(2) + ' MB';
}

function formatTotalSize() {
    const total = selectedFiles.reduce((sum, f) => sum + f.size, 0);
    return formatFileSize(total);
}

function escapeHtml(text) {
    if (!text) return '';
    const div = document.createElement('div');
    div.textContent = text;
    return div.innerHTML;
}

async function startConversion() {
    if (selectedFiles.length === 0) {
        showToast('Please select .ncm files first', 'warning');
        return;
    }
    if (isConverting) return;

    isConverting = true;
    const button = document.getElementById('convert-btn');
    const progress = document.getElementById('convert-progress');
    const bar = document.getElementById('progress-bar');
    const pct = document.getElementById('progress-percent');
    const ptext = document.getElementById('progress-text');
    const results = document.getElementById('convert-results');
    const resultsSection = document.getElementById('convert-results-section');

    // Get output format
    const outputFormat = document.querySelector('input[name="outputFormat"]:checked')?.value || 'mp3';

    button.disabled = true;
    button.innerHTML = '<span class="spinner-border spinner-border-sm me-2"></span>Converting...';
    progress.classList.remove('d-none');
    results.innerHTML = '';
    resultsSection.classList.add('d-none');

    // Update all files to "processing"
    updateFileStatusAll('processing');

    let successCount = 0;
    let failCount = 0;

    try {
        const formData = new FormData();
        selectedFiles.forEach(f => formData.append('files', f));

        ptext.textContent = 'Decrypting and converting...';

        const res = await fetch('/api/convert/batch', {
            method: 'POST',
            headers: { 'Authorization': 'Bearer ' + getToken() },
            body: formData
        });

        const data = await res.json();

        if (!res.ok) {
            throw new Error(data.message || 'Conversion failed');
        }

        // Complete progress
        bar.style.width = '100%';
        pct.textContent = '100%';
        ptext.textContent = 'Conversion complete!';

        const items = data.data || [];
        successCount = items.filter(item => item.filePath !== null && item.filePath !== undefined).length;
        failCount = items.length - successCount;

        // Show results
        setTimeout(() => {
            resultsSection.classList.remove('d-none');
            document.getElementById('result-title').textContent =
                `✅ Conversion Complete (${successCount}/${items.length} successful)`;
            document.getElementById('result-summary').textContent =
                `${successCount} converted · ${failCount} failed`;

            results.innerHTML = items.map((item, i) => {
                const success = item.filePath !== null && item.filePath !== undefined;
                return `
                    <div class="convert-result-item ${success ? 'success' : 'error'}">
                        <div class="result-icon">${success ? '✅' : '❌'}</div>
                        <div class="result-info">
                            <div class="result-filename">${escapeHtml(item.originalName || item.filename)}</div>
                            <div class="result-detail">
                                ${success
                                    ? `→ ${escapeHtml(item.filename)} · ${formatFileSize(item.size)} · .${item.format}`
                                    : 'Conversion failed: invalid or corrupted file'}
                            </div>
                        </div>
                        ${success ? `
                            <div class="result-action">
                                <a href="/api/convert/file/${encodeURIComponent(item.filename)}" class="download-btn" download>
                                    <i class="bi bi-download me-1"></i>Download
                                </a>
                            </div>
                        ` : ''}
                    </div>
                `;
            }).join('');

            // Update file list status
            updateFileStatusAll(successCount > 0 ? 'success' : 'error');

            showToast(data.message || `Converted ${successCount}/${items.length} files`);
        }, 500);

    } catch (e) {
        bar.style.width = '0%';
        pct.textContent = 'Error';
        ptext.textContent = 'Conversion failed';
        showToast('Conversion failed: ' + e.message, 'error');
        updateFileStatusAll('error');
    } finally {
        isConverting = false;
        button.disabled = false;
        button.innerHTML = '<i class="bi bi-arrow-repeat me-2"></i>Convert All';
    }
}

function updateFileStatusAll(status) {
    document.querySelectorAll('.convert-file-item').forEach((item, i) => {
        const badge = item.querySelector('.file-status-badge');
        if (badge) {
            const statusMap = {
                'pending': { text: 'Pending', class: 'pending' },
                'processing': { text: 'Converting...', class: 'processing' },
                'success': { text: '✓ Done', class: 'success' },
                'error': { text: '✕ Failed', class: 'error' }
            };
            const s = statusMap[status] || statusMap.pending;
            badge.textContent = s.text;
            badge.className = 'file-status-badge ' + s.class;
        }
    });
}
