package com.app.kdownloader.platform

internal const val YT_DLP_UNKNOWN_FAILURE = "yt-dlp terminó con un error desconocido."

/**
 * Turns the raw yt-dlp error output into something the user can act on.
 *
 * [fallback] is used when no `ERROR:` line was captured (for example when only the exit code is
 * known). The original line is always appended so failures stay debuggable.
 */
internal fun describeYtDlpFailure(errors: List<String>, fallback: String?): String {
    val raw = errors.lastOrNull()
        ?: fallback?.trim()?.takeIf { it.isNotEmpty() }
        ?: return YT_DLP_UNKNOWN_FAILURE

    val hint = when {
        raw.contains("HTTP Error 403", ignoreCase = true) ||
            raw.contains("Forbidden", ignoreCase = true) ->
            "El servidor rechazó la descarga (HTTP 403). Casi siempre indica que yt-dlp está " +
                "desactualizado o que el sitio exige verificación; actualiza yt-dlp y reintenta."

        raw.contains("Sign in to confirm", ignoreCase = true) ||
            raw.contains("not a bot", ignoreCase = true) ->
            "El sitio pidió confirmar que no eres un bot. Reintenta más tarde o usa otro enlace."

        raw.contains("Unable to extract initial state", ignoreCase = true) ||
            raw.contains("please report this issue", ignoreCase = true) ->
            "El sitio cambió su web y esta versión de yt-dlp todavía no puede extraer el vídeo. " +
                "Actualiza yt-dlp; si ya es la última versión, el sitio aún no está soportado."

        raw.contains("deleted or geo-restricted", ignoreCase = true) ||
            raw.contains("not available in your country", ignoreCase = true) ||
            raw.contains("not available in your region", ignoreCase = true) ||
            raw.contains("not made this video available in your country", ignoreCase = true) ||
            raw.contains("blocked in your country", ignoreCase = true) ->
            "El vídeo no existe, es privado o está bloqueado en tu región."

        raw.contains("Private video", ignoreCase = true) ||
            raw.contains("members-only", ignoreCase = true) ||
            raw.contains("Join this channel", ignoreCase = true) ->
            "El vídeo es privado o solo para miembros del canal, así que requiere una sesión con " +
                "cuenta."

        // A postprocessing failure names ffmpeg but means the installed binary failed;
        // it needs the original error line, not a "missing ffmpeg" hint.
        raw.contains("Postprocessing", ignoreCase = true) -> return raw

        // Only when ffmpeg is reported *missing*.
        raw.contains("ffmpeg/ffprobe", ignoreCase = true) ||
            raw.contains("ffmpeg/avconv", ignoreCase = true) ||
            raw.contains("ffmpeg or ffprobe", ignoreCase = true) ||
            raw.contains("ffmpeg not found", ignoreCase = true) ||
            raw.contains("ffmpeg is not installed", ignoreCase = true) ||
            raw.contains("ffmpeg location does not exist", ignoreCase = true) ||
            raw.contains("install ffmpeg", ignoreCase = true) ||
            raw.contains("ffprobe not found", ignoreCase = true) ->
            "Falta ffmpeg, necesario para unir imagen y sonido o convertir el audio. " +
                "Instálalo y vuelve a intentarlo."

        raw.contains("Requested format is not available", ignoreCase = true) ->
            "Este vídeo no ofrece el formato o la calidad solicitada."

        raw.contains("File name too long", ignoreCase = true) ||
            raw.contains("ENAMETOOLONG", ignoreCase = true) ->
            "El nombre del archivo es demasiado largo para el sistema de archivos. " +
                "Reintenta con otro enlace o acorta el título del contenido."

        raw.contains("Unsupported URL", ignoreCase = true) ->
            "yt-dlp no reconoce ese enlace como un medio descargable."

        else -> return raw
    }

    return "$hint\n$raw"
}

/**
 * Explains why an audio download kept its original container when ffmpeg is not installed
 * (the UI offered "MP3 · 320 kbps" but the file is e.g. an Opus webm). Shared by desktop and
 * Android so both report the same caveat.
 */
internal fun audioWithoutConversionMessage(filePath: String?): String {
    val name = filePath?.substringAfterLast('/')?.substringAfterLast('\\')
    val extension = name?.substringAfterLast('.', "")?.trim()?.ifEmpty { null } ?: "original"
    return "Audio guardado sin convertir ($extension). " +
        "No se encontró ffmpeg para obtener el formato elegido."
}
