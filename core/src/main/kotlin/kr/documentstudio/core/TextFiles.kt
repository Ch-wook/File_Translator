package kr.documentstudio.core

import java.io.File
import java.util.Locale

/** Recognition only: scripts/configuration are data and are never executed. */
object TextFiles {
    private val extensions = setOf(
        "txt", "text", "log", "csv", "tsv", "md", "markdown", "mdown", "mkd", "mdx", "rst", "adoc",
        "env", "ini", "cfg", "conf", "config", "properties", "json", "jsonl", "ndjson", "yaml", "yml", "toml",
        "xml", "html", "htm", "css", "scss", "sass", "less", "svg", "sql", "graphql", "gql",
        "kt", "kts", "java", "py", "pyi", "js", "mjs", "cjs", "jsx", "ts", "tsx", "vue", "svelte",
        "c", "h", "cc", "cpp", "cxx", "hpp", "cs", "go", "rs", "rb", "php", "swift", "dart", "r",
        "sh", "bash", "zsh", "fish", "ps1", "bat", "cmd", "gradle", "cmake", "sbt", "tf", "tfvars",
        "gitignore", "gitattributes", "editorconfig", "dockerignore", "npmrc", "yarnrc", "lock", "patch", "diff"
    )
    private val names = setOf("dockerfile", "containerfile", "makefile", "gnumakefile", "cmakelists.txt", "gemfile", "rakefile", "procfile", "license", "licence", "readme", "authors", "changelog", "gradlew", ".env", ".gitignore", ".gitattributes", ".editorconfig", ".dockerignore", ".npmrc", ".yarnrc", ".bashrc", ".zshrc", ".profile")
    private val applicationMimes = setOf("application/json", "application/ld+json", "application/x-ndjson", "application/xml", "application/yaml", "application/x-yaml", "application/toml", "application/javascript", "application/x-javascript", "application/x-sh", "application/sql")
    fun accepts(name: String, mime: String?): Boolean {
        val base = name.substringAfterLast('/').lowercase(Locale.ROOT)
        val type = mime?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
        return base in names || base.startsWith(".env.") || base.startsWith("dockerfile.") || base.startsWith("containerfile.") ||
            base.substringAfterLast('.', "") in extensions || type?.startsWith("text/") == true || type in applicationMimes
    }
    fun isMarkdown(name: String, mime: String?): Boolean = name.substringAfterLast('.', "").lowercase(Locale.ROOT) in setOf("md", "markdown", "mdown", "mkd") || mime?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)=="text/markdown"
    fun read(file: File, encoding: String="UTF-8"): TextContent {
        require(file.length()<=2L*1024*1024) {"텍스트 편집은 2 MiB 이하 파일을 지원합니다."}
        // Enforce the limit again while reading in case the source changes size.
        val bytes=file.inputStream().use {input ->
            val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192)
            while(out.size()<=2*1024*1024) {
                val read=input.read(buffer,0,minOf(buffer.size,2*1024*1024+1-out.size()))
                if(read<0)break
                out.write(buffer,0,read)
            }
            out.toByteArray()
        }
        return TextContent.decode(bytes,encoding)
    }
    fun saveName(name: String, format: Format): String = if(format==Format.TXT || format==Format.MD) name else name.substringBeforeLast('.',name)+"."+format.extension
}
