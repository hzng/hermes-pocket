package dev.hermes.pocket

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.IOException
import java.io.InputStream
import java.net.Socket

// The temporary local port receives a code only. The button on the returned
// page opens the app without a URL parameter, bearer token, or authorization code.
internal object BrowserReturn {
    private const val LIMIT=32768

    internal fun readCode(input:InputStream,port:Int,expectedState:String):String? {
        val text=StringBuilder()
        while(text.length<LIMIT){
            val next=input.read()
            if(next<0)return null
            text.append(next.toChar())
            if(next==10 && text.endsWith("\r\n\r\n"))break
        }
        if(!text.endsWith("\r\n\r\n"))return null
        val lines=text.toString().split("\r\n")
        val request=lines.first().split(' ')
        if(request.size!=3 || request[0]!="GET" || request[2] !in listOf("HTTP/1.1","HTTP/1.0"))return null
        val target=request[1]
        if(!target.startsWith("/callback?") || target.length>8192 || '#' in target)return null
        val hosts=lines.drop(1).filter{it.substringBefore(':').trim().equals("Host",true)}
        if(hosts.singleOrNull()?.substringAfter(':')?.trim()!="127.0.0.1:$port")return null
        val uri="http://127.0.0.1:$port$target".toHttpUrlOrNull() ?: return null
        if(uri.queryParameterValues("state")!=listOf(expectedState) || "error" in uri.queryParameterNames)return null
        return uri.queryParameterValues("code").singleOrNull()?.takeIf {it.isNotBlank() && it.length<=4096}
    }

    fun receive(peer:Socket,state:String,html:String):String? {
        val code=try{
            peer.soTimeout=3500
            readCode(peer.getInputStream().buffered(),peer.localPort,state)
        }catch(_:IOException){return null}
        val nonce=newId().replace("-","")
        val body=(if(code==null)"Invalid sign-in request. Return to Hermes Pocket and try again."
            else html.replace("__NONCE__",nonce)).toByteArray()
        val type=if(code==null)"text/plain" else "text/html"
        val status=if(code==null)"400 Bad Request" else "200 OK"
        val headers=listOf(
            "HTTP/1.1 $status","Content-Type: $type; charset=utf-8","Content-Length: ${body.size}",
            "Cache-Control: no-store","Referrer-Policy: no-referrer","X-Content-Type-Options: nosniff",
            "Content-Security-Policy: default-src 'none'; style-src 'nonce-$nonce'; script-src 'nonce-$nonce'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'",
            "Connection: close","",""
        ).joinToString("\r\n")
        try{
            peer.getOutputStream().apply {write(headers.toByteArray());write(body);flush()}
        }catch(_:IOException){
            // A browser closing its tab cannot invalidate a verified callback.
        }
        return code
    }
}
