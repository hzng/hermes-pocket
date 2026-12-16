import { readFileSync, writeFileSync } from 'node:fs'
const frames=readFileSync("app/src/main/assets/sprig.json","utf8")
const html=String.raw`<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Sprig · Hermes Pocket</title>
<style>
*{box-sizing:border-box}body{margin:0;min-height:100svh;background:#101211;color:#f3f6f2;font:16px system-ui,sans-serif;display:grid;place-items:center}
main{text-align:center;padding:30px 16px;max-width:850px;width:100%}header{font-size:13px;letter-spacing:2px;font-weight:620;color:#a6aea8}h1{font-size:clamp(36px,6vw,62px);letter-spacing:-.05em;margin:8px 0 3px}p{color:#bac0bb;font-size:18px;min-height:2.7em;margin:8px auto 20px}
svg{display:block;margin:auto;width:min(100%,650px);max-height:52vh;touch-action:manipulation;cursor:pointer}
nav{display:flex;justify-content:center;flex-wrap:wrap;gap:8px}button{display:flex;align-items:center;gap:9px;font:inherit;color:#d8ddd9;border:1px solid #343933;background:#1c201e;border-radius:26px;padding:13px 19px;cursor:pointer}
button:before{content:"";width:9px;height:9px;border-radius:9px;background:var(--c)}
button[aria-pressed=true]{background:var(--c);color:#101211;border-color:var(--c)}button[aria-pressed=true]:before{background:#142316}
button:focus-visible{outline:2px solid white;outline-offset:4px}button:hover{border-color:var(--c)}
</style>
<main><header>HERMES POCKET</header>
<svg viewBox="-170 -25 900 610" aria-label="Sprig, animated vector mascot" role="img">
<defs>
<radialGradient id="glow"><stop stop-color="#bffa89" stop-opacity=".16"/><stop offset="1" stop-color="#bffa89" stop-opacity="0"/></radialGradient>
<linearGradient id="paint" x2=".7" y2="1"><stop stop-color="#fff" stop-opacity=".3"/><stop offset=".6" stop-color="#fff" stop-opacity="0"/><stop offset="1" stop-color="#111" stop-opacity=".1"/></linearGradient>
<path id="spark" d="M0 -28 Q2 -2 26 0 Q2 2 0 28 Q-2 2 -26 0 Q-2 -2 0 -28"/>
</defs>
<circle cx="280" cy="280" r="312" fill="url(#glow)"/>
<g stroke="#bffa89" fill="none" stroke-width="1.5"><ellipse cx="280" cy="280" rx="390" ry="152" transform="rotate(-21 280 280)" opacity=".23"/><ellipse cx="280" cy="280" rx="365" ry="152" transform="rotate(23 280 280)" opacity=".15"/></g>
<g fill="#bffa89"><use href="#spark" transform="translate(542 105)"/><use href="#spark" transform="translate(94 56) scale(.55)"/><use href="#spark" fill="white" transform="translate(-10 380) scale(.58)"/><circle cx="600" cy="430" r="8"/><circle cx="-76" cy="220" r="6"/></g>
<g id="figure"><path id="body"/><use href="#body" fill="url(#paint)"/><g fill="#121512"><path id="left"/><path id="right"/></g><path id="smile" d="M211 265 Q233 231 255 265 M270 274 Q292 240 314 274" stroke="#121512" fill="none" stroke-linecap="round" stroke-width="15"/></g>
</svg>
<h1>Sprig</h1><p aria-live="polite"></p><nav></nav>
</main><script>
const poses=POSE_DATA
const labels=['Idle','Thinking','Curious','Error','Success'], captions=['Ready when you are.','Reading your trip note…','Waiting for your approval.','Connection lost. Checking delivery…','Your reply is ready.']
const colors=['#bffa89','#b2d9ff','#ffdd8c','#ffa384','#bffa89']
const $=id=>document.getElementById(id), reduced=matchMedia('(prefers-reduced-motion: reduce)').matches
let index=0,begin=0,from=poses[0],now=poses[0],smile=0,startSmile=0
function select(i){
  from=now;begin=performance.now();index=i;startSmile=smile
  document.querySelector('p').textContent=captions[i]
  document.querySelectorAll('button').forEach((b,k)=>b.setAttribute('aria-pressed',i===k))
  $('body').style.fill=colors[i]
  if(reduced) render(begin)
}
labels.forEach((label,i)=>{const b=document.createElement('button');b.textContent=label;b.style.setProperty('--c',colors[i]);b.onclick=()=>select(i);document.querySelector('nav').append(b)})
document.querySelector('svg').onclick=()=>select((index+1)%5)
function render(time){
  const t=reduced?0:time/1000, f=reduced?1:Math.min(1,Math.max(0,(time-begin)/330)), w=f*f*(3-2*f)
  now=poses[index].map((part,j)=>part.map((n,k)=>n*w+from[j][k]*(1-w)))
  smile=startSmile*(1-w)+(index===4?w:0)
  const y=8*Math.sin(t*Math.PI/2)-25*smile*Math.abs(Math.sin(1.5*Math.PI*t))
  $('figure').setAttribute('transform','translate('+(6*Math.sin(t*Math.PI)+(index===3?3*Math.sin(t*19):0))+' '+y+')')
  $('smile').style.opacity=smile
  now.forEach((part,j)=>{
    const el=$(['body','left','right'][j]);el.setAttribute('d','M'+part.slice(0,2).join(' ')+' Q'+part.slice(2).join(' ')+'Z')
    if(j){
      el.style.opacity=1-smile
      const cy=el.getBBox().y+el.getBBox().height/2,b=Math.min(1,Math.max(.08,10*Math.abs((t+j*.013)%4-3.23)))
      el.setAttribute('transform','translate('+(6*Math.tanh(5*Math.sin(t*Math.PI/3)))+' '+cy*(1-b)+') scale(1 '+b+')')
    }
  })
  if(!reduced)requestAnimationFrame(render)
}
select(0);if(!reduced){$('body').style.transition='fill .32s';requestAnimationFrame(render)}
</script></html>`
writeFileSync('../Sprig.html',html.replace('POSE_DATA',frames))
