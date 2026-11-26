@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.quietinterval

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLElement
import kotlin.io.encoding.Base64

private const val JOURNAL_KEY = "quiet-interval.journal"

private object BrowserJournal : SnapshotStore {
    override fun read(): String? = window.localStorage.getItem(JOURNAL_KEY)
    override fun write(snapshot: String) = window.localStorage.setItem(JOURNAL_KEY, snapshot)
}

private object BrowserAlerts : Alerts {
    override fun present(deadline: Deadline) {
        val message = if (deadline.kind == BlockKind.Focus) "Focus target reached. Overtime has started." else "Break target reached. Overtime has started."
        val notice = document.getElementById("announcements") as HTMLElement
        notice.textContent = message
        notice.hidden = false
        window.setTimeout({ notice.hidden = true; null }, 8_000)
        deadline.chime?.let(::preview)
    }

    override fun preview(chime: Chime) = playChime(Base64.encode(chime.wave()))
}

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    acquireJournalLock { status ->
        val startup = document.getElementById("startup") as HTMLElement
        if (status != 0) {
            document.getElementById("startup-message")?.textContent =
                if (status == 1) "Day Dial is already open in another tab. Close that tab, then retry here."
                else "Open Day Dial over HTTPS or localhost in a browser with Web Locks support."
            (document.getElementById("retry") as HTMLElement).hidden = false
        } else {
            val controller = FocusController(BrowserJournal, BrowserAlerts)
            document.addEventListener("visibilitychange", { controller.refresh() })
            val root = document.getElementById("quiet-app") as HTMLElement
            ComposeViewport(root) {
                SideEffect { startup.hidden = true }
                FocusHeartbeat(controller)
                CompositionLocalProvider(LocalInlineEditors provides true, LocalBackupFiles provides BrowserBackupFiles) {
                    QuietIntervalApp(controller, prefersReducedMotion = { window.matchMedia("(prefers-reduced-motion: reduce)").matches })
                }
            }
        }
    }
}

@JsFun("""(respond) => {
    if (!navigator.locks) {
        respond(2);
        return;
    }
    navigator.locks.request('quiet-interval.journal', { ifAvailable: true }, lock => {
        if (!lock) {
            respond(1);
            return;
        }
        respond(0);
        return new Promise(() => {});
    }).catch(() => respond(2));
}""")
private external fun acquireJournalLock(respond: (Int) -> Unit)

@JsFun("""(wave) => {
    const context = globalThis.quietIntervalAudio;
    if (!context) return;
    const ticket = (globalThis.quietIntervalChimeTicket ?? 0) + 1;
    globalThis.quietIntervalChimeTicket = ticket;
    context.resume()
        .then(() => context.decodeAudioData(Uint8Array.from(atob(wave), character => character.charCodeAt(0)).buffer))
        .then(buffer => {
            if (globalThis.quietIntervalChimeTicket !== ticket) return;
            globalThis.quietIntervalChimeSource?.stop();
            const source = context.createBufferSource();
            source.buffer = buffer;
            source.connect(context.destination);
            source.onended = () => {
                source.disconnect();
                if (globalThis.quietIntervalChimeSource === source) globalThis.quietIntervalChimeSource = null;
            };
            globalThis.quietIntervalChimeSource = source;
            source.start();
        }).catch(() => {});
}""")
private external fun playChime(wave: String)
