document.getElementById('retry').addEventListener('click', () => location.reload());
addEventListener('error', event => {
    if (document.getElementById('startup').hidden) return;
    if (event.target instanceof HTMLScriptElement || event instanceof ErrorEvent) {
        document.getElementById('startup-message').textContent =
            'The timer could not load. Open it from its web server in a browser with WebAssembly GC and WebGL support.';
        document.getElementById('retry').hidden = false;
    }
}, true);

addEventListener('unhandledrejection', () => {
    if (!document.getElementById('startup').hidden) {
        document.getElementById('startup-message').textContent =
            'The timer could not start. Check that this browser supports WebAssembly GC and WebGL, then try again.';
        document.getElementById('retry').hidden = false;
    }
});

function enableChime() {
    if (!globalThis.AudioContext) return;
    globalThis.quietIntervalAudio ??= new AudioContext();
    globalThis.quietIntervalAudio.resume().catch(() => {});
}

addEventListener('pointerdown', enableChime, { once: true });
addEventListener('keydown', enableChime, { once: true });
