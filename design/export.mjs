// node design/export.mjs /path/to/open-mascot-studio (b83ca3863f4e35424342d42538873af1bacddf9f)
import { pathToFileURL } from 'node:url'
import { resolve } from 'node:path'
import { writeFileSync } from 'node:fs'
const {createDefinition,buildScene}=await import(pathToFileURL(resolve(process.argv[2],'packages/open-mascot/src/index.js')))
const d=createDefinition({name:'Sprig',shape:'wide',color:'#C0F783',renderMode:'projected-3d'})
Object.assign(d.face,{eyeGap:52,eyeWidth:24,eyeHeight:53,eyeColor:'#142316',eyeY:0})
d.expressions.neutral.pose.blob.roll=-4
d.expressions.curious.pose.blob.roll=-12
d.expressions.uneasy.pose.blob.squash=0.1
d.expressions.beaming.pose.blob.squash=-0.07
writeFileSync('design/sprig.json',JSON.stringify(d,null,2))
const raw=['neutral','skyward','curious','uneasy','beaming'].map(name=>{
  const {blob,eyes}=buildScene(d,d.expressions[name].pose)
  return [blob,...eyes].map(s=>s.path)
})
const points=raw.map(paths=>paths.map(path=>{
  if(!/^M[\d., Q\-]+Z$/.test(path))throw Error('expected quadratic path')
  return path.match(/-?[\d.]+/g).map(n=>Math.round(+n*10)/10)
}))
for(const frame of points)frame.forEach((path,i)=>{if(path.length!==points[0][i].length)throw Error('topology changed')})
writeFileSync('app/src/main/assets/sprig.json', JSON.stringify(points))
writeFileSync('app/src/main/res/drawable/pebble.xml',`<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="560" android:viewportHeight="560">
    <path android:fillColor="#151815" android:pathData="M0,0H560V560H0Z"/>
    ${raw[0].map((path,i)=>'<path android:fillColor="'+(i?d.face.eyeColor:d.blob.color)+'" android:pathData="'+path+'"/>').join('\n    ')}
</vector>\n`)
