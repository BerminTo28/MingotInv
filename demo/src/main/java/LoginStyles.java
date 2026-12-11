
import java.io.PrintWriter;

public final class LoginStyles {

    private LoginStyles() {}

    public static void print(PrintWriter out) {
        out.println("""
                <style>
                :root {
                    color-scheme: light;
                    --navy-950: #011836;
                    --navy-900: #002454;
                    --navy-700: #052857;
                    --navy-600: #1a4486;
                    --gold-500: #cb9c35;
                    --gold-400: #ddb559;
                    --gold-600: #8f6b22;
                    --ink: #25262b;
                    --ink-muted: #4f5562;
                    --surface: #ffffff;
                    --muted: #f4f6fa;
                    --line: #e3e8f0;
                    --danger: #a3212a;
                    --success: #246b4a;
                }

                * { box-sizing: border-box; }
                html, body { min-height: 100%; }
                body {
                    margin: 0;
                    background: var(--muted);
                    color: var(--ink);
                    font-family: "Inter", "Segoe UI", sans-serif;
                    font-size: 15px;
                    line-height: 1.55;
                    -webkit-font-smoothing: antialiased;
                }
                a { color: inherit; }
                a:focus-visible, button:focus-visible, input:focus-visible {
                    outline: 3px solid var(--gold-500);
                    outline-offset: 3px;
                }
                .page-shell { min-height: 100vh; display: flex; flex-direction: column; }
                .institution-heading {
                    width: 100%;
                    margin: 0 auto clamp(28px, 4vh, 42px);
                    display: flex;
                    flex-direction: column;
                    align-items: center;
                    gap: 5px;
                    color: var(--navy-900);
                    text-align: center;
                }
                .institution-heading img {
                    width: clamp(62px, 8vh, 84px);
                    height: clamp(62px, 8vh, 84px);
                    object-fit: contain;
                    flex: 0 0 auto;
                }
                .brand-copy { display: flex; flex-direction: column; align-items: center; }
                .brand-country {
                    margin-bottom: 3px;
                    color: var(--ink-muted);
                    font-size: 10px;
                    font-weight: 700;
                    letter-spacing: .13em;
                    text-transform: uppercase;
                }
                .brand-ministry {
                    font-family: "Newsreader", Georgia, serif;
                    font-size: 21px;
                    font-weight: 700;
                    line-height: 1.05;
                    white-space: nowrap;
                }
                .brand-direction {
                    margin-top: 5px;
                    color: var(--ink-muted);
                    font-size: 12px;
                    font-weight: 500;
                }
                .auth-layout {
                    width: 100%;
                    flex: 1;
                    min-height: 520px;
                    margin: 0;
                    display: grid;
                    grid-template-columns: repeat(2, minmax(0, 1fr));
                    overflow: hidden;
                    background: var(--surface);
                }
                .welcome-panel {
                    position: relative;
                    min-height: 100%;
                    padding: clamp(38px, 5vw, 88px);
                    display: flex;
                    flex-direction: column;
                    justify-content: flex-start;
                    overflow: hidden;
                    background:
                        radial-gradient(ellipse at 86% 16%, rgba(203, 156, 53, .16), transparent 34%),
                        linear-gradient(145deg, var(--navy-900), var(--navy-950));
                    border-right: 5px solid var(--gold-500);
                    color: #fff;
                }
                .welcome-panel::after {
                    position: absolute;
                    right: -100px;
                    bottom: 55px;
                    width: 320px;
                    height: 320px;
                    border: 1px solid rgba(255, 255, 255, .09);
                    border-radius: 50%;
                    content: "";
                    box-shadow: 0 0 0 42px rgba(255, 255, 255, .025), 0 0 0 84px rgba(255, 255, 255, .02);
                    pointer-events: none;
                }
                .welcome-content, .welcome-bottom { position: relative; z-index: 1; }
                .welcome-content { margin-top: clamp(24px, 4vh, 42px); text-align: center; }
                .eyebrow {
                    margin: 0;
                    color: var(--gold-400);
                    font-size: 11px;
                    font-weight: 700;
                    letter-spacing: .14em;
                    line-height: 1.5;
                    text-transform: uppercase;
                }
                .welcome-panel .eyebrow { display: flex; align-items: center; justify-content: center; gap: 10px; }
                .status-dot {
                    width: 7px;
                    height: 7px;
                    border-radius: 50%;
                    background: var(--gold-400);
                    box-shadow: 0 0 0 4px rgba(221, 181, 89, .14);
                }
                .welcome-panel h1 {
                    max-width: 850px;
                    margin: 28px auto 20px;
                    font-family: "Newsreader", Georgia, serif;
                    font-size: clamp(38px, 4vw, 60px);
                    font-weight: 600;
                    letter-spacing: -.025em;
                    line-height: 1.02;
                }
                .welcome-panel h1 span { color: var(--gold-400); }
                .welcome-description {
                    max-width: 620px;
                    margin: 0 auto;
                    color: rgba(255, 255, 255, .78);
                    font-size: 17px;
                    line-height: 1.8;
                }
                .welcome-bottom {
                    max-width: 520px;
                    margin-top: auto;
                    padding-top: 40px;
                    display: flex;
                    align-items: flex-start;
                    gap: 15px;
                    color: rgba(255, 255, 255, .76);
                    font-size: 13px;
                    line-height: 1.6;
                }
                .welcome-bottom p { margin: 0; }
                .welcome-bottom strong { color: #fff; font-size: 13px; letter-spacing: .09em; }
                .welcome-rule { width: 3px; min-height: 37px; flex: 0 0 auto; background: var(--gold-500); }
                .login-panel {
                    align-self: stretch;
                    width: 100%;
                    padding: clamp(36px, 4vw, 72px) clamp(32px, 4vw, 72px);
                    display: flex;
                    flex-direction: column;
                    align-items: center;
                    justify-content: center;
                }
                .login-heading, .login-panel form, .security-note {
                    width: min(100%, 410px);
                }
                .login-heading { text-align: center; }
                .login-panel form { margin: 0 auto; }
                .login-eyebrow { color: var(--navy-600); }
                .login-heading h2 {
                    margin: 8px 0 7px;
                    color: var(--navy-900);
                    font-family: "Newsreader", Georgia, serif;
                    font-size: 35px;
                    font-weight: 600;
                    letter-spacing: -.02em;
                    line-height: 1.15;
                }
                .login-intro { margin: 0 0 28px; color: var(--ink-muted); font-size: 13px; }
                .input-container { margin-top: 19px; }
                .input-label {
                    display: block;
                    margin-bottom: 7px;
                    color: #323844;
                    font-size: 12px;
                    font-weight: 700;
                    text-align: center;
                }
                .input-wrapper { position: relative; }
                .input-field {
                    width: 100%;
                    height: 49px;
                    padding: 0 13px;
                    border: 1px solid #d8dee8;
                    border-radius: 4px;
                    background: #fff;
                    color: var(--ink);
                    font-family: inherit;
                    font-size: 13px;
                    text-align: center;
                    transition: border-color .15s, box-shadow .15s;
                }
                .input-field::placeholder { color: #89909d; opacity: 1; }
                .input-field:focus { border-color: var(--navy-600); box-shadow: 0 0 0 3px rgba(26, 68, 134, .1); outline: none; }
                .password-wrapper .input-field { padding-right: 48px; }
                .toggle-password-btn {
                    position: absolute;
                    top: 50%;
                    right: 7px;
                    width: 36px;
                    height: 36px;
                    display: grid;
                    place-items: center;
                    transform: translateY(-50%);
                    border: 0;
                    border-radius: 4px;
                    background: transparent;
                    color: #687286;
                    cursor: pointer;
                }
                .toggle-password-btn:hover { background: var(--muted); color: var(--navy-700); }
                .toggle-password-btn svg { width: 19px; height: 19px; fill: none; stroke: currentColor; stroke-width: 1.7; stroke-linecap: round; stroke-linejoin: round; }
                .btn-container { margin-top: 25px; }
                .login-button {
                    width: 100%;
                    min-height: 49px;
                    padding: 0 16px;
                    position: relative;
                    display: flex;
                    align-items: center;
                    justify-content: center;
                    border: 1px solid var(--navy-700);
                    border-radius: 4px;
                    background: var(--navy-700);
                    color: #fff;
                    font-family: inherit;
                    font-size: 12px;
                    font-weight: 700;
                    letter-spacing: .06em;
                    text-transform: uppercase;
                    cursor: pointer;
                    transition: background .15s, border-color .15s, transform .15s;
                }
                .login-button:hover { border-color: var(--navy-900); background: var(--navy-900); }
                .login-button:active { transform: translateY(1px); }
                .login-button:disabled { cursor: wait; opacity: .7; }
                .budget-link { margin-top: 12px; text-decoration: none; }
                .button-arrow { position: absolute; right: 16px; color: var(--gold-400); font-size: 20px; font-weight: 400; line-height: 1; }
                .form-meta { margin-top: 15px; text-align: center; }
                .forgot-password-link {
                    color: var(--navy-600);
                    font-size: 12px;
                    font-weight: 600;
                    text-decoration: none;
                }
                .forgot-password-link:hover { color: var(--navy-900); text-decoration: underline; text-underline-offset: 3px; }
                .security-note {
                    margin: 30px 0 0;
                    padding-top: 17px;
                    border-top: 1px solid var(--line);
                    color: var(--ink-muted);
                    font-size: 11px;
                    text-align: center;
                }
                .security-note span { margin-right: 7px; color: var(--gold-600); font-size: 8px; vertical-align: 2px; }
                .error-message, .success-message {
                    margin: 0 0 17px;
                    padding: 11px 12px;
                    border: 1px solid;
                    border-radius: 4px;
                    font-size: 12px;
                    line-height: 1.5;
                }
                .error-message { border-color: #efc8ca; background: #fff5f5; color: var(--danger); }
                .success-message { border-color: #c9e2d4; background: #f2faf5; color: var(--success); }
                .site-footer {
                    width: 100%;
                    min-height: 55px;
                    margin: 0;
                    padding: 0 clamp(24px, 5vw, 72px);
                    display: flex;
                    align-items: center;
                    justify-content: space-between;
                    gap: 20px;
                    border-top: 1px solid var(--line);
                    color: var(--ink-muted);
                    font-size: 11px;
                }
                .site-footer a { color: var(--navy-700); font-weight: 600; text-decoration: none; }
                .site-footer a:hover { text-decoration: underline; }
                @media (max-width: 760px) {
                    .auth-layout { grid-template-columns: 1fr; }
                    .welcome-panel { min-height: 360px; padding: 44px clamp(28px, 7vw, 72px); border-right: 0; border-bottom: 5px solid var(--gold-500); }
                    .welcome-panel h1 { margin-top: 22px; font-size: clamp(36px, 6vw, 48px); }
                    .welcome-description { max-width: 620px; font-size: 15px; }
                    .welcome-bottom { margin-top: 34px; }
                    .login-panel { min-height: 480px; padding: 52px 32px; }
                }
                @media (max-width: 520px) {
                    .institution-heading { margin-bottom: 28px; }
                    .institution-heading img { width: 58px; height: 58px; }
                    .brand-country { font-size: 9px; }
                    .brand-ministry { font-size: clamp(14px, 4.8vw, 17px); }
                    .brand-direction { font-size: 10px; }
                    .welcome-panel { min-height: 340px; padding: 36px 24px; }
                    .welcome-panel h1 { font-size: clamp(32px, 8vw, 42px); }
                    .welcome-description { font-size: 13px; }
                    .login-panel { min-height: 460px; padding: 40px 24px; }
                    .site-footer { min-height: 62px; align-items: flex-start; justify-content: center; flex-direction: column; gap: 3px; padding: 10px 16px; font-size: 10px; }
                }
                @media (prefers-reduced-motion: reduce) {
                    *, *::before, *::after { scroll-behavior: auto !important; transition-duration: .01ms !important; }
                }
                </style>
                """);
    }
}