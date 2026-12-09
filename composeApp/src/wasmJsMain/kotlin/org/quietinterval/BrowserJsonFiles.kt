@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package org.quietinterval

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal object BrowserJsonFiles : JsonFiles {
    override suspend fun save(name: String, text: String): Boolean {
        downloadJsonFile(name, text)
        return true
    }

    override suspend fun open(kind: JsonFileKind): String? = suspendCancellableCoroutine { result ->
        selectJsonFile(kind.maxBytes) { text, status ->
            when (status) {
                0 -> result.resume(text)
                1 -> result.resumeWithException(JsonFileTooLarge())
                else -> result.resumeWithException(IllegalStateException("Could not read the selected file"))
            }
        }
    }
}

@JsFun("""(name, text) => {
    const url = URL.createObjectURL(new Blob([text], { type: 'application/json' }));
    const link = document.createElement('a');
    link.href = url;
    link.download = name;
    link.hidden = true;
    document.body.append(link);
    try {
        link.click();
    } finally {
        link.remove();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
    }
}""")
private external fun downloadJsonFile(name: String, text: String)

@JsFun("""(limit, respond) => {
    const input = document.createElement('input');
    input.type = 'file';
    input.accept = '.json,application/json';
    input.hidden = true;
    input.addEventListener('cancel', () => {
        input.remove();
        respond(null, 0);
    }, { once: true });
    input.addEventListener('change', async () => {
        const file = input.files[0];
        input.remove();
        if (!file) return respond(null, 0);
        if (file.size > limit) return respond(null, 1);
        let text;
        try {
            text = new TextDecoder('utf-8', { fatal: true }).decode(await file.arrayBuffer());
        } catch (_) {
            return respond(null, 2);
        }
        respond(text, 0);
    }, { once: true });
    document.body.append(input);
    try {
        input.click();
    } catch (_) {
        input.remove();
        respond(null, 2);
    }
}""")
private external fun selectJsonFile(limit: Int, respond: (String?, Int) -> Unit)
