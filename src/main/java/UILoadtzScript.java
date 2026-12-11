
public class UILoadtzScript {

    public static String getScript(String contextPath, String csrfToken) {
        StringBuilder sb = new StringBuilder();

        sb.append("<script>\n");
        sb.append("const CTX = '").append(escJs(contextPath)).append("';\n");
        sb.append("const CSRF_TOKEN = '").append(escJs(csrfToken)).append("';\n");

        sb.append("""
            console.log('[Loadtz] Script chargé. CTX =', CTX,
                '| CSRF =', CSRF_TOKEN ? 'oui' : 'NON');

            // =====================================================
            // COMPTEUR
            // =====================================================

            function updateResultsCount(n) {
                const el = document.getElementById('resultsCount');
                if (!el) return;

                el.textContent = n + (n > 1 ? ' transferts' : ' transfert');
            }

            // =====================================================
            // SUPPRESSION
            // =====================================================

            document.addEventListener('click', function(event) {

                const button = event.target.closest('.js-delete-loadtz');

                if (!button) return;

                event.preventDefault();
                event.stopPropagation();

                const id = button.dataset.deleteId;

                console.log('[Loadtz] Clic détecté. ID =', id);

                if (!id) {
                    alert('Identifiant du transfert introuvable.');
                    return;
                }

                supprimer(id, button);
            });

            async function supprimer(id, button) {

                if (!confirm(
                    'Supprimer ce transfert ? Le fichier et ses données associées seront définitivement supprimés.'
                )) {
                    return;
                }

                button.disabled = true;

                const params = new URLSearchParams();
                params.append('csrfToken', CSRF_TOKEN);

                const url = CTX + '/admin/loadtz/delete/' +
                            encodeURIComponent(id);

                console.log('[Loadtz] Envoi POST :', url);

                try {

                    const response = await fetch(url, {
                        method: 'POST',
                        credentials: 'same-origin',
                        headers: {
                            'Content-Type': 'application/x-www-form-urlencoded',
                            'X-Requested-With': 'XMLHttpRequest'
                        },
                        body: params.toString()
                    });

                    console.log('[Loadtz] HTTP :', response.status);
                    console.log('[Loadtz] URL finale :', response.url);
                    console.log('[Loadtz] Redirection :', response.redirected);

                    if (response.redirected) {
                        alert('Votre session a expiré. Reconnectez-vous.');
                        window.location.reload();
                        return;
                    }

                    if (response.status === 204) {

                        const row = button.closest('tr');

                        if (row) {
                            row.style.transition =
                                'opacity .3s ease, transform .3s ease';
                            row.style.opacity = '0';
                            row.style.transform = 'translateX(-20px)';

                            setTimeout(() => {
                                row.remove();

                                const remaining = document.querySelectorAll(
                                    '#dataTable tbody tr'
                                ).length;

                                updateResultsCount(remaining);

                                if (remaining === 0) {
                                    window.location.reload();
                                }
                            }, 300);
                        } else {
                            window.location.reload();
                        }

                        alert('Transfert supprimé avec succès.');
                        return;
                    }

                    if (response.status === 403) {
                        alert('Accès refusé ou jeton CSRF invalide.');
                        return;
                    }

                    if (response.status === 404) {
                        alert('Transfert introuvable.');
                        return;
                    }

                    const message = await response.text();

                    console.error('[Loadtz] Erreur serveur :', message);

                    alert('Échec de la suppression. Code HTTP : ' +
                          response.status);

                } catch (error) {

                    console.error('[Loadtz] Erreur JavaScript :', error);

                    alert('Erreur lors de la communication avec le serveur.');

                } finally {
                    button.disabled = false;
                }
            }

            // =====================================================
            // FILTRES EN DIRECT
            // =====================================================

            function liveFilter() {

                const table = document.getElementById('dataTable');
                const filtersForm = document.getElementById('filtersForm');

                if (!table || !filtersForm) {
                    updateResultsCount(0);
                    return;
                }

                const inputs = filtersForm.querySelectorAll('input');

                const q = Array.from(inputs)
                    .map(i => i.value.toLowerCase().trim())
                    .filter(v => v)
                    .join(' ');

                const indicator = document.getElementById('liveIndicator');

                if (indicator) {
                    indicator.classList.add('active');

                    setTimeout(
                        () => indicator.classList.remove('active'),
                        400
                    );
                }

                let visibles = 0;

                table.querySelectorAll('tbody tr').forEach(row => {

                    const txt = row.textContent.toLowerCase();
                    const tokens = q.split(' ').filter(t => t);

                    const match = tokens.every(t => txt.includes(t));

                    row.style.display = match ? '' : 'none';

                    if (match) visibles++;
                });

                updateResultsCount(visibles);
            }

            // =====================================================
            // INITIALISATION
            // =====================================================

            document.addEventListener('DOMContentLoaded', () => {

                const filtersForm =
                    document.getElementById('filtersForm');

                if (!filtersForm) {
                    console.warn('[Loadtz] #filtersForm introuvable');
                    return;
                }

                let searchTimer = null;

                filtersForm.querySelectorAll('input, select')
                    .forEach(inp => {

                        if (inp.tagName === 'INPUT') {

                            inp.addEventListener('input', () => {

                                clearTimeout(searchTimer);

                                searchTimer = setTimeout(liveFilter, 120);
                            });

                        } else if (inp.tagName === 'SELECT') {

                            inp.addEventListener('change', () => {
                                filtersForm.submit();
                            });
                        }
                    });

                document.addEventListener('keydown', e => {

                    if (e.key === 'Enter' &&
                        e.target.tagName === 'INPUT') {

                        filtersForm.submit();
                    }
                });

                console.log('[Loadtz] Filtres initialisés');
            });
            """);

        sb.append("</script>");

        return sb.toString();
    }

    private static String escJs(String s) {

        if (s == null) return "";

        StringBuilder out = new StringBuilder(s.length() + 8);

        for (int i = 0; i < s.length(); i++) {

            char c = s.charAt(i);

            switch (c) {

                case '\\' -> out.append("\\\\");
                case '\'' -> out.append("\\'");
                case '"' -> out.append("\\\"");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '<' -> out.append("\\u003C");
                case '>' -> out.append("\\u003E");
                case '&' -> out.append("\\u0026");
                case '\u2028' -> out.append("\\u2028");
                case '\u2029' -> out.append("\\u2029");

                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04X", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }

        return out.toString();
    }
}
