package dev.hermes.pocket

import org.junit.Assert.*
import org.junit.Test

class BrowserReturnTest {
    private fun code(path:String,host:String="127.0.0.1:8765",method:String="GET")=
        BrowserReturn.readCode("$method $path HTTP/1.1\r\nHost: $host\r\n\r\n".byteInputStream(),8765,"expected")

    @Test fun acceptsOnlyAnUnambiguousCallback(){
        val ok="/callback?state=expected&code=temporary"
        assertEquals("temporary",code(ok))
        assertNull(code(ok,method="POST"))
        assertNull(code(ok,"127.0.0.1:8766"))
        assertNull(code(ok,"127.0.0.1:8765\r\nHost: example.test"))
        for(invalid in listOf("$ok&code=other","$ok&state=other","$ok&error=rejected","$ok#fragment",
            "/another?state=expected&code=temporary","/callback?code=temporary","$ok"+"x".repeat(33000))){
            assertNull(code(invalid))
        }
    }
    @Test fun tailnetAddressGetsHttpsOnly(){
        assertEquals("https://pi.example.ts.net",pairingOrigin(" pi.example.ts.net/ ",Route.Private))
        for(address in listOf("http://pi.example.ts.net","pi.example.ts.net/callback?code=private","example.org"))
            assertTrue(runCatching{pairingOrigin(address,Route.Private)}.isFailure)
        for(address in listOf("pi.example.ts.net","https://100.100.100.100"))
            assertTrue(runCatching{pairingOrigin(address,Route.Internet)}.isFailure)
    }
}
