/* === Multi-language Support System (i18n) === */

const I18n = (function() {
    let currentLang = localStorage.getItem('language') || 'zh';
    let translations = {};
    let loaded = false;
    let callbacks = [];

    const LANGUAGES = {
        zh: { name: '中文', flag: '🇨🇳' },
        ja: { name: '日本語', flag: '🇯🇵' },
        en: { name: 'English', flag: '🇬🇧' }
    };

    async function loadLanguage(lang) {
        try {
            const response = await fetch(`/i18n/${lang}.json`);
            if (!response.ok) {
                // Fallback: try backend API path
                const resp2 = await fetch(`/api/i18n/${lang}`);
                if (!resp2.ok) throw new Error('Failed to load language');
                const wrapper = await resp2.json();
                // ApiResponse 包裹格式: { success: true, data: { ... } }
                translations = wrapper.data || wrapper;
            } else {
                translations = await response.json();
            }
            currentLang = lang;
            loaded = true;
            localStorage.setItem('language', lang);
            document.documentElement.lang = lang;
            applyTranslations();
            notifyCallbacks();
        } catch (e) {
            console.warn('Failed to load language:', lang, e);
        }
    }

    function applyTranslations() {
        document.querySelectorAll('[data-i18n]').forEach(el => {
            const key = el.dataset.i18n;
            const text = translate(key);
            if (text && text !== key) {
                el.textContent = text;
            }
        });

        document.querySelectorAll('[data-i18n-placeholder]').forEach(el => {
            const key = el.dataset.i18nPlaceholder;
            const text = translate(key);
            if (text && text !== key) {
                el.placeholder = text;
            }
        });

        document.querySelectorAll('[data-i18n-title]').forEach(el => {
            const key = el.dataset.i18nTitle;
            const text = translate(key);
            if (text && text !== key) {
                el.title = text;
            }
        });
    }

    function translate(key) {
        if (!key) return key;
        // JSON 资源文件使用扁平键名: { "nav.home": "首页" }
        let value = translations[key];
        return typeof value === 'string' ? value : key;
    }

    function notifyCallbacks() {
        callbacks.forEach(cb => cb(currentLang));
    }

    function onChange(callback) {
        callbacks.push(callback);
    }

    async function init() {
        const savedLang = localStorage.getItem('language') || 'zh';
        await loadLanguage(savedLang);
    }

    function getCurrentLang() {
        return currentLang;
    }

    function getLanguages() {
        return LANGUAGES;
    }

    return {
        init,
        translate,
        applyTranslations,
        loadLanguage,
        getCurrentLang,
        getLanguages,
        onChange,
        LANGUAGES
    };
})();

// Initialize when DOM is ready
document.addEventListener('DOMContentLoaded', () => {
    I18n.init().then(() => {
        // Create language switcher
        createLanguageSwitcher();

        // Apply i18n to dynamically loaded content — use debounce + disconnect to prevent infinite loops
        let observerTimer;
        const observer = new MutationObserver(() => {
            clearTimeout(observerTimer);
            observerTimer = setTimeout(() => {
                observer.disconnect();
                I18n.applyTranslations();
                observer.observe(document.body, { childList: true, subtree: true });
            }, 100);
        });
        observer.observe(document.body, { childList: true, subtree: true });
    });
});

function createLanguageSwitcher() {
    // Try to find navbar first, otherwise use sidebar or page-top
    const navbar = document.querySelector('.navbar .container-fluid');
    const authCard = document.querySelector('.auth-card');

    const targetParent = navbar || authCard || document.body;
    const useInline = !navbar; // Auth pages use inline layout instead of navbar

    // Remove existing switcher
    const existing = document.getElementById('language-switcher-container');
    if (existing) existing.remove();

    const container = document.createElement('div');
    container.id = 'language-switcher-container';
    container.className = 'language-switcher-container';
    container.style.cssText = useInline
        ? 'display:flex;align-items:center;justify-content:center;margin-top:16px;position:relative;'
        : 'display:flex;align-items:center;margin-left:12px;position:relative;';

    const currentLang = I18n.getCurrentLang();
    const langs = I18n.getLanguages();

    container.innerHTML = `
        <button id="language-btn" class="language-btn" title="Switch Language">
            <span id="lang-flag">${langs[currentLang]?.flag || '🌐'}</span>
            <span id="lang-name" style="margin-left:4px;font-size:12px">${langs[currentLang]?.name || currentLang}</span>
            <i class="bi bi-chevron-down" style="margin-left:4px;font-size:10px"></i>
        </button>
        <div id="language-dropdown" class="language-dropdown" style="display:none">
            ${Object.entries(langs).map(([code, info]) => `
                <div class="language-option ${code === currentLang ? 'active' : ''}" data-lang="${code}">
                    <span>${info.flag}</span>
                    <span style="margin-left:8px">${info.name}</span>
                </div>
            `).join('')}
        </div>
    `;

    if (useInline && authCard) {
        // Auth pages: append after auth card
        authCard.parentNode.appendChild(container);
    } else if (navbar) {
        // Navbar pages: insert into navbar collapse
        const navbarCollapse = navbar.querySelector('.navbar-collapse');
        if (navbarCollapse) {
            navbarCollapse.appendChild(container);
        } else {
            navbar.appendChild(container);
        }
    } else {
        document.body.appendChild(container);
    }

    // Event handlers (same as before)
    const btn = container.querySelector('#language-btn');
    const dropdown = container.querySelector('#language-dropdown');

    btn.addEventListener('click', (e) => {
        e.stopPropagation();
        dropdown.style.display = dropdown.style.display === 'none' ? 'block' : 'none';
    });

    dropdown.querySelectorAll('.language-option').forEach(opt => {
        opt.addEventListener('click', async () => {
            const lang = opt.dataset.lang;
            await I18n.loadLanguage(lang);
            document.getElementById('lang-flag').textContent = I18n.getLanguages()[lang]?.flag || '🌐';
            document.getElementById('lang-name').textContent = I18n.getLanguages()[lang]?.name || lang;
            dropdown.querySelectorAll('.language-option').forEach(o => o.classList.remove('active'));
            opt.classList.add('active');
            dropdown.style.display = 'none';
        });
    });

    document.addEventListener('click', (e) => {
        if (!container.contains(e.target)) {
            dropdown.style.display = 'none';
        }
    });
}

// Shortcut function for templates
function __(key) {
    return I18n.translate(key);
}
