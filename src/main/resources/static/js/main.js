/* ==========================================================================
   THƯ VIỆN TRI THỨC VIỆT — UI INTERACTIONS, THEME & ACCESSIBILITY CONTROLLER
   ========================================================================== */
(function () {
    'use strict';

    const THEME_KEY = 'qltv-theme';
    const SIDEBAR_KEY = 'qltv-sidebar-collapsed';

    function getActiveTheme() {
        return document.documentElement.getAttribute('data-theme') || 'light';
    }

    function applyTheme(theme, persist) {
        document.documentElement.setAttribute('data-theme', theme);
        if (persist) {
            try {
                localStorage.setItem(THEME_KEY, theme);
            } catch (_) {
                /* ignore storage restrictions */
            }
        }
        document.querySelectorAll('[data-theme-toggle]').forEach(function (btn) {
            const isDark = theme === 'dark';
            btn.setAttribute('aria-pressed', String(isDark));
            btn.setAttribute('aria-label', isDark ? 'Chuyển sang giao diện sáng' : 'Chuyển sang giao diện tối');
            btn.setAttribute('title', isDark ? 'Giao diện sáng' : 'Giao diện tối');
        });
        window.dispatchEvent(new CustomEvent('qltv:themechange', { detail: { theme: theme } }));
    }

    document.addEventListener('DOMContentLoaded', function () {
        // 1. Sync Theme Toggle Buttons
        applyTheme(getActiveTheme(), false);

        document.querySelectorAll('[data-theme-toggle]').forEach(function (btn) {
            btn.addEventListener('click', function () {
                const next = getActiveTheme() === 'dark' ? 'light' : 'dark';
                applyTheme(next, true);
            });
        });

        // 2. Adaptive Admin Sidebar (Desktop Rail Collapse + Mobile Scrim Drawer)
        const sidebarBtn = document.getElementById('sidebarCollapse');
        const sidebar = document.getElementById('sidebar');

        if (sidebar) {
            let scrim = document.getElementById('sidebarOverlay');
            if (!scrim) {
                scrim = document.createElement('div');
                scrim.id = 'sidebarOverlay';
                scrim.className = 'sidebar-scrim';
                scrim.setAttribute('aria-hidden', 'true');
                document.body.appendChild(scrim);
            }

            const mobileViewport = window.matchMedia('(max-width: 1023.98px)');
            const content = document.getElementById('content');
            let desktopCollapsed = false;
            try {
                desktopCollapsed = localStorage.getItem(SIDEBAR_KEY) === '1';
            } catch (_) {
                /* ignore */
            }

            const closeMobileDrawer = function (restoreFocus) {
                sidebar.classList.remove('show');
                scrim.classList.remove('active');
                document.body.classList.remove('drawer-open');
                sidebar.removeAttribute('role');
                sidebar.removeAttribute('aria-modal');
                if (content) content.inert = false;
                if (restoreFocus && sidebarBtn) sidebarBtn.focus();
                sidebar.inert = mobileViewport.matches;
                sidebar.classList.toggle('collapsed', !mobileViewport.matches && desktopCollapsed);
                if (sidebarBtn) sidebarBtn.setAttribute('aria-expanded', String(!mobileViewport.matches && !desktopCollapsed));
            };

            const openMobileDrawer = function () {
                sidebar.inert = false;
                sidebar.classList.remove('collapsed');
                sidebar.classList.add('show');
                sidebar.setAttribute('role', 'dialog');
                sidebar.setAttribute('aria-modal', 'true');
                scrim.classList.add('active');
                document.body.classList.add('drawer-open');
                if (sidebarBtn) sidebarBtn.setAttribute('aria-expanded', 'true');
                sidebar.querySelector('[data-sidebar-close]').focus();
                if (content) content.inert = true;
            };

            closeMobileDrawer(false);

            sidebar.querySelectorAll('a[title], button[title]').forEach(function (control) {
                if (!control.hasAttribute('aria-label')) {
                    control.setAttribute('aria-label', control.getAttribute('title'));
                }
            });

            if (sidebarBtn) {
                sidebarBtn.addEventListener('click', function () {
                    if (mobileViewport.matches) {
                        if (sidebar.classList.contains('show')) closeMobileDrawer(true);
                        else openMobileDrawer();
                    } else {
                        desktopCollapsed = sidebar.classList.toggle('collapsed');
                        sidebarBtn.setAttribute('aria-expanded', String(!desktopCollapsed));
                        try {
                            localStorage.setItem(SIDEBAR_KEY, desktopCollapsed ? '1' : '0');
                        } catch (_) {
                            /* ignore */
                        }
                    }
                });
            }

            scrim.addEventListener('click', function () { closeMobileDrawer(true); });
            sidebar.querySelectorAll('[data-sidebar-close]').forEach(function (button) {
                button.addEventListener('click', function () { closeMobileDrawer(true); });
            });

            document.addEventListener('keydown', function (e) {
                if (!mobileViewport.matches || !sidebar.classList.contains('show')) return;
                if (e.key === 'Escape') {
                    e.preventDefault();
                    closeMobileDrawer(true);
                } else if (e.key === 'Tab') {
                    const controls = Array.from(sidebar.querySelectorAll('a[href], button:not(:disabled), [tabindex="0"]'))
                        .filter(function (element) { return element.getClientRects().length > 0; });
                    const first = controls[0];
                    const last = controls[controls.length - 1];
                    if (e.shiftKey && document.activeElement === first) {
                        e.preventDefault();
                        last.focus();
                    } else if (!e.shiftKey && document.activeElement === last) {
                        e.preventDefault();
                        first.focus();
                    }
                }
            });

            mobileViewport.addEventListener('change', function () {
                closeMobileDrawer(sidebar.contains(document.activeElement));
            });
        }

        // 3. Accessible Show/Hide Password Toggles
        document.querySelectorAll('[data-password-toggle]').forEach(function (btn) {
            btn.addEventListener('click', function () {
                const targetId = btn.getAttribute('data-password-toggle');
                const input = targetId
                    ? document.getElementById(targetId)
                    : btn.parentElement.querySelector('input');
                if (!input) return;

                const reveal = input.type === 'password';
                input.type = reveal ? 'text' : 'password';
                btn.setAttribute('aria-pressed', String(reveal));
                btn.setAttribute('aria-label', reveal ? 'Ẩn mật khẩu' : 'Hiện mật khẩu');
                btn.setAttribute('title', reveal ? 'Ẩn mật khẩu' : 'Hiện mật khẩu');

                const eyeOpen = btn.querySelector('.icon-eye-open');
                const eyeOff = btn.querySelector('.icon-eye-off');
                if (eyeOpen && eyeOff) {
                    eyeOpen.classList.toggle('d-none', reveal);
                    eyeOff.classList.toggle('d-none', !reveal);
                }
            });
        });

        // 4. Prevent Double Submission & Show Loading Feedback on POST Forms
        document.querySelectorAll('form[method="post"], form[method="POST"]').forEach(function (form) {
            form.addEventListener('submit', function (e) {
                if (e.defaultPrevented) return;
                if (form.dataset.submitting === 'true') {
                    e.preventDefault();
                    return;
                }
                const submitBtn = e.submitter || form.querySelector('button[type="submit"]:not([data-no-loading])');
                if (submitBtn && submitBtn.hasAttribute('data-no-loading')) return;
                if (submitBtn && !submitBtn.disabled) {
                    form.dataset.submitting = 'true';
                    window.setTimeout(function () {
                        if (e.defaultPrevented) {
                            delete form.dataset.submitting;
                            return;
                        }
                        submitBtn.disabled = true;
                        submitBtn.setAttribute('aria-busy', 'true');
                        if (!submitBtn.querySelector('.btn-spinner')) {
                            const spinner = document.createElement('span');
                            spinner.className = 'btn-spinner';
                            spinner.setAttribute('aria-hidden', 'true');
                            submitBtn.prepend(spinner);
                        }
                    }, 0);
                }
            });
        });

        // Back/forward cache restores the page without DOMContentLoaded.
        window.addEventListener('pageshow', function () {
            document.querySelectorAll('form[data-submitting="true"]').forEach(function (form) {
                delete form.dataset.submitting;
                form.querySelectorAll('[aria-busy="true"]').forEach(function (button) {
                    button.disabled = false;
                    button.removeAttribute('aria-busy');
                    button.querySelector('.btn-spinner')?.remove();
                });
            });
        });

        // 5. Keep errors and warnings until dismissed; pause success notices while reading.
        document.querySelectorAll('.alert-success.alert-dismissible.show').forEach(function (alertEl) {
            let timerId = null;
            const pauseClose = function () {
                window.clearTimeout(timerId);
            };
            const scheduleClose = function () {
                pauseClose();
                timerId = window.setTimeout(function () {
                    if (alertEl && alertEl.classList.contains('show') && window.bootstrap && window.bootstrap.Alert) {
                        const bsAlert = window.bootstrap.Alert.getOrCreateInstance(alertEl);
                        bsAlert.close();
                    }
                }, 8000);
            };
            alertEl.addEventListener('mouseenter', pauseClose);
            alertEl.addEventListener('focusin', pauseClose);
            alertEl.addEventListener('mouseleave', function () {
                if (!alertEl.contains(document.activeElement)) scheduleClose();
            });
            alertEl.addEventListener('focusout', function (event) {
                if (!alertEl.contains(event.relatedTarget) && !alertEl.matches(':hover')) scheduleClose();
            });
            scheduleClose();
        });
    });
})();
