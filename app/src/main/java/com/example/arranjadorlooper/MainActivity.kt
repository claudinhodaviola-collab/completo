override fun onShowFileChooser(
    view: WebView?,
    callback: ValueCallback<Array<Uri>>?,
    params: FileChooserParams?
): Boolean {
    fileCallback?.onReceiveValue(null)
    fileCallback = callback
    val acceptTypes = params?.acceptTypes ?: emptyArray()
    val wantsJson = acceptTypes.any { it.contains("json", ignoreCase = true) }

    val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        type = if (wantsJson) "application/json" else "*/*"
    }
    return try {
        @Suppress("DEPRECATION")
        startActivityForResult(Intent.createChooser(intent, "Selecionar arquivo"), reqPickFile)
        true
    } catch (_: Exception) {
        try {
            val fallback = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            @Suppress("DEPRECATION")
            startActivityForResult(fallback, reqPickFile)
            true
        } catch (e: Exception) {
            fileCallback = null
            Toast.makeText(this@MainActivity, "Erro ao abrir seletor: ${e.message}", Toast.LENGTH_LONG).show()
            false
        }
    }
}
