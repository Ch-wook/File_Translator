package kr.documentstudio.core

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class DeveloperTextFilesTest {
    private fun input(bytes: ByteArray)=File.createTempFile("developer-file-",".bin").apply {writeBytes(bytes);deleteOnExit()}
    @Test fun developmentNamesAndProviderMimeTypesKeepActualTextBytes(){
        val bytes="키=값\r\nHEADER=%PDF-1.7\r\n<script>notExecuted()</script>\r\n".toByteArray()
        val file=input(bytes)
        for(name in listOf(".env",".env.production",".gitignore",".editorconfig","Dockerfile","Dockerfile.dev","Makefile","main.kt","app.tsx","config.json","settings.yaml","Cargo.lock","script.sh","index.html","schema.sql")){
            val detected=FormatDetector.inspect(file,name,"application/octet-stream")
            assertEquals(name,Format.TXT,detected.format);assertArrayEquals(name,bytes,detected.text!!.encode())
            assertEquals(name,TextFiles.saveName(name,detected.format))
        }
        assertEquals(Format.TXT,FormatDetector.detect(file,"opaque-provider-name","APPLICATION/JSON; charset=utf-8"))
        assertEquals(Format.MD,FormatDetector.detect(file,"README.MD","application/octet-stream"))
        assertEquals(Format.MD,FormatDetector.detect(file,"notes.markdown",null))
        assertEquals(Format.TXT,FormatDetector.detect(file,"component.mdx",null))
    }
    @Test fun originalEncodingBomAndLineEndingsRoundTrip(){
        val text="이름=문서 스튜디오\r\nENABLED=true\r\n"
        for(content in listOf(TextContent(text,"UTF-8",true),TextContent(text,"UTF-16LE",true),TextContent(text,"MS949",false))){
            val bytes=content.encode();val found=FormatDetector.inspect(input(bytes),".env","application/octet-stream",content.charset)
            assertEquals(content,found.text);assertArrayEquals(bytes,found.text!!.encode())
        }
        val ansi="\u001b[31mERROR 한글\u001b[0m\b\n".toByteArray()
        assertArrayEquals(ansi,FormatDetector.inspect(input(ansi),"build.log","text/plain").text!!.encode())
        assertEquals(".env.local",TextFiles.saveName(".env.local",Format.TXT))
        assertEquals("Dockerfile",TextFiles.saveName("Dockerfile",Format.TXT))
        assertEquals("README.markdown",TextFiles.saveName("README.markdown",Format.MD))
    }
    @Test fun binaryAndUnrecognizedDataNeverBecomeExecutableOrTextDocuments(){
        for(bytes in listOf(byteArrayOf(1,2,3,0),byteArrayOf(0x89.toByte(),0xFF.toByte(),0x80.toByte()),"MZ\u0001\u0002".toByteArray())){
            try{FormatDetector.detect(input(bytes),".env","application/octet-stream");fail("Binary input was accepted")}catch(expected: IllegalArgumentException){}catch(expected: java.nio.charset.CharacterCodingException){}
        }
        try{FormatDetector.detect(input("unknown".toByteArray()),"opaque.bin","application/octet-stream");fail("Unknown binary type accepted")}catch(expected: IllegalArgumentException){}
    }
    @Test fun oversizedTextFailsBeforeUnboundedDecodeAndKeepsSource(){
        val file=input(ByteArray(2*1024*1024+1){65});val length=file.length()
        try{FormatDetector.inspect(file,"huge.log",null);fail("Too large")}catch(expected: IllegalArgumentException){}
        assertEquals(length,file.length());assertEquals(65,file.inputStream().use {it.read()})
    }
    @Test fun structuredDocumentsKeepTheirNativeEngineEvenWithADeveloperFilename(){
        val file=File.createTempFile("native-document-",".bin").apply {deleteOnExit()}
        Templates.create(Format.DOCX,file)
        assertEquals(Format.DOCX,FormatDetector.inspect(file,".env","text/plain").format)
        val pdf=input("%PDF-1.7\n".toByteArray())
        assertEquals(Format.PDF,FormatDetector.detect(pdf,"config.json","application/json"))
    }
}
