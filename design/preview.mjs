// Use the gallery rendered by the Android instrumentation test so the desktop
// preview shows the same artwork and timings as the native app.
import { readFileSync, writeFileSync } from 'node:fs'
const asset = ext => 'data:image/'+ext+';base64,'+readFileSync('docs/sprig.'+ext).toString('base64')
writeFileSync('../Sprig.html',`<!doctype html><html lang="en"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Sprig · Hermes Pocket</title>
<style>
*{box-sizing:border-box}body{margin:0;min-height:100svh;background:#101616;color:#f3f6f2;font:16px system-ui,sans-serif;display:grid;place-items:center}
main{text-align:center;padding:32px 14px;max-width:780px;width:100%}header{font-size:13px;letter-spacing:2px;font-weight:620;color:#a6aea8}
h1{font-size:clamp(36px,6vw,56px);letter-spacing:-.05em;margin:0}p{color:#bac0bb;font-size:17px;min-height:2.6em;margin:6px auto 14px}
figure{width:min(100%,290px);aspect-ratio:200/180;position:relative;overflow:hidden;margin:12px auto 0;cursor:pointer}
img{width:400%;position:absolute;top:0;left:0}
nav{display:flex;justify-content:center;flex-wrap:wrap;gap:9px}
button{font:inherit;color:#d8ddd9;border:1px solid #343d39;background:#1c2422;border-radius:26px;padding:12px 20px;cursor:pointer}
button[aria-pressed=true]{background:#bffa89;color:#101211}
button:focus-visible{outline:2px solid white;outline-offset:4px}button:hover{border-color:#bffa89}
</style>
<main><header>HERMES POCKET</header>
<figure><picture><source media="(prefers-reduced-motion: reduce)" srcset="${asset('png')}"><img alt="" src="${asset('gif')}"></picture></figure>
<h1>Sprig</h1><p aria-live="polite"></p><nav></nav>
</main><script>
const labels=['Idle','Curious','Thinking','Working','Approval','Success','Error','Icon']
const captions=['Ready when you are.','Tap Sprig at sign-in for a wink.','Thinking through a reply…','Reading your trip note…','Waiting for your approval.','Your reply is ready.','Something needs attention.','The Android launcher icon.']
let index=0
function select(i) {
  index=i
  const el=document.querySelector('img')
  el.style.transform='translate('+(-25*(i%4))+'%, '+(-50*Math.floor(i/4))+'%)'
  el.alt='Sprig, '+labels[i]
  document.querySelector('p').textContent=captions[i]
  document.querySelectorAll('button').forEach((b,k)=>b.setAttribute('aria-pressed',i===k))
}
labels.forEach((label,i)=>{const b=document.createElement('button');b.textContent=label;b.onclick=()=>select(i);document.querySelector('nav').append(b)})
document.querySelector('figure').onclick=()=>select((index+1)%labels.length)
select(0)
</script></html>`)
