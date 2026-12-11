const $=id=>document.getElementById(id);
const esc=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const KEY='campusmart_state_v2';
const DAYS=['Senin','Selasa','Rabu','Kamis','Jumat','Sabtu'],DS=['SEN','SEL','RAB','KAM','JUM','SAB'];
const TR={motor:{n:'Sepeda Motor',i:'🏍'},krl:{n:'KRL / Transit',i:'🚆'},mobil:{n:'Mobil Pribadi',i:'🚗'},jalan:{n:'Jalan Kaki',i:'🚶'}};
const DEF={classTime:'08:00',mandi:20,sarapan:15,packing:10,transport:'motor',times:{motor:30,krl:45,mobil:40,jalan:15},routeMin:null,routeInfo:'',
 macet:false,sibuk:false,toleransi:false,extra:0,alarmOn:false,origin:'',destination:'',schedules:[],attendance:[],checks:{}};
let S=load();
function load(){try{const o=JSON.parse(localStorage.getItem(KEY)||'null');if(o)return Object.assign(JSON.parse(JSON.stringify(DEF)),o,{times:Object.assign({},DEF.times,o.times||{})});}catch(e){}
 // migrasi jadwal versi lama
 try{const old=JSON.parse(localStorage.getItem('campusmartSchedules')||'[]');const d=JSON.parse(JSON.stringify(DEF));
  d.schedules=old.map(s=>({subject:s.subject,day:Math.max(0,DAYS.indexOf(s.day)),time:s.time,room:s.room||'',sks:2}));return d;}catch(e){}
 return JSON.parse(JSON.stringify(DEF));}
function save(){try{localStorage.setItem(KEY,JSON.stringify(S));}catch(e){}}
const P=(k)=>{try{return localStorage.getItem('campusmart_'+k)||''}catch(e){return ''}};

/* ---------- waktu ---------- */
const toMin=t=>{const [h,m]=(t||'08:00').split(':').map(Number);return h*60+m};
const f2=n=>String(n).padStart(2,'0');
const fmt=m=>{const v=((Math.round(m)%1440)+1440)%1440;return f2(Math.floor(v/60))+':'+f2(v%60)};
const prepTotal=()=>S.mandi+S.sarapan+S.packing;
const travel=()=>S.routeMin!=null?S.routeMin:S.times[S.transport];
const bufTotal=()=>(S.macet?10:0)+(S.sibuk?10:0)+(S.toleransi?10:0)+S.extra;
function calc(cls){const cm=toMin(cls||S.classTime),tr=travel(),bf=bufTotal(),pr=prepTotal();
 const dep=cm-tr-bf,wake=dep-pr;return{cm,tr,bf,pr,dep,wake,arrive:dep+tr,total:pr+tr+bf};}
const sksEnd=(t,sks)=>fmt(toMin(t)+sks*50);
const dkey=d=>d.getFullYear()+'-'+f2(d.getMonth()+1)+'-'+f2(d.getDate());
const todayIdx=()=>(new Date().getDay()+6)%7;
let selDay=Math.min(todayIdx(),5),view='kalkulator',prevView='kalkulator';

/* ---------- navigasi ---------- */
const TITLES={mundur:'Hitung Mundur Aktif',kustom:'Kustomisasi Rutinitas'};
function show(id){prevView=(['mundur','kustom'].includes(view))?prevView:view;view=id;
 document.querySelectorAll('.screen').forEach(s=>s.classList.toggle('on',s.id==='s-'+id));
 const sub=!!TITLES[id];$('backBtn').style.display=sub?'block':'none';$('logo').style.display=sub?'none':'flex';
 $('scrTitle').style.display=sub?'block':'none';$('scrTitle').textContent=TITLES[id]||'';
 const tab=sub?(id==='mundur'?'kalkulator':'profil'):id;
 document.querySelectorAll('nav button').forEach(b=>b.classList.toggle('on',b.dataset.t===tab));
 window.scrollTo(0,0);renderAll();
 if(id==='rute')setTimeout(()=>{initMap();if(map)map.invalidateSize()},80);}
function nav(id){view=id;show(id)}
function goBack(){show(prevView||'kalkulator')}
function toast(m){const t=$('toast');t.textContent=m;t.classList.add('on');clearTimeout(toast.h);toast.h=setTimeout(()=>t.classList.remove('on'),2600)}

/* ---------- aksi umum ---------- */
function setFlag(k,v){S[k]=!!v;save();renderAll()}
function adj(k,d){S[k]=Math.max(0,S[k]+d);save();renderAll()}
function setPrep(k,v){S[k]=Math.max(0,Math.round(Number(v))||0);save();renderAll()}
function adjTravel(d){if(S.routeMin!=null)S.routeMin=Math.max(0,S.routeMin+d);else S.times[S.transport]=Math.max(0,S.times[S.transport]+d);save();renderAll()}
function setTrMin(v){S.times[S.transport]=Math.max(0,Number(v)||0);S.routeMin=null;save();renderAll()}
function setTransport(k){S.transport=k;S.routeMin=null;S.routeInfo='';save();renderAll()}
function addBuf(n){S.extra+=n;save();renderAll();toast('Buffer +'+n+' menit. Berangkat lebih awal '+n+' menit.')}
function saveRoutine(){save();toast('Rutinitas default disimpan ✓')}
function resetAll(){if(confirm('Hapus semua jadwal, rutinitas, dan profil di browser ini?')){localStorage.removeItem(KEY);['userName','campusName','major'].forEach(k=>localStorage.removeItem('campusmart_'+k));localStorage.removeItem('campusmartSchedules');S=JSON.parse(JSON.stringify(DEF));['userName','campusName','major','origin','destination'].forEach(i=>$(i).value='');renderAll();toast('Data dihapus')}}
function saveProfile(){['userName','campusName','major'].forEach(id=>{try{localStorage.setItem('campusmart_'+id,$(id).value.trim())}catch(e){}});renderAll();toast('Profil berhasil disimpan ✓')}

/* ---------- render ---------- */
function renderAll(){
 const c=calc();
 // kalkulator
 $('hWake').textContent=fmt(c.wake);$('hTotal').textContent='Total '+c.total+' menit persiapan & jalan';
 $('hNote').textContent=c.wake<0?'⚠ Waktu bangun jatuh di hari sebelumnya.':'Bangun lebih lambat dari ini berisiko terlambat.';
 $('tWake').textContent=fmt(c.wake);$('tDep').textContent=fmt(c.dep);$('tClass').textContent=fmt(c.cm);
 $('tPrep').textContent=c.pr+' mnt persiapan';$('tTravel').textContent=c.tr+' mnt jalan';$('tBuf').textContent=c.bf?'buffer '+c.bf+' mnt':'tanpa buffer';
 $('hArrive').textContent=fmt(c.arrive)+' WIB';
 if($('classTime').value!==S.classTime)$('classTime').value=S.classTime;
 $('classPills').innerHTML=['07:30','08:00','10:15','13:00','15:30'].map(t=>`<button class="pill ${S.classTime===t?'on':''}" onclick="setClass('${t}')">${t}</button>`).join('');
 $('prepVal').textContent='Total '+c.pr+' menit';[['pM','mandi'],['pS','sarapan'],['pP','packing']].forEach(([i,k])=>{const el=$(i);if(document.activeElement!==el)el.value=S[k]});
 $('travVal').textContent=c.tr+' Menit';$('trLabel').textContent=S.routeMin!=null?('hasil rute'+(S.routeInfo?' '+S.routeInfo:'')):TR[S.transport].n;
 ['swMacet','swMacet2','kMacet'].forEach(i=>$(i).checked=S.macet);$('kSibuk').checked=S.sibuk;$('kTol').checked=S.toleransi;$('swAlarm').checked=S.alarmOn;
 $('calcTable').innerHTML=`<div class="r"><span>Jam Masuk Kuliah</span><b>${fmt(c.cm)} WIB</b></div>
  <div class="r"><span>Waktu Keberangkatan<small>(${fmt(c.cm)} − ${c.tr} mnt perjalanan${c.bf?' − '+c.bf+' mnt buffer':''})</small></span><b>${fmt(c.dep)} WIB</b></div>
  <div class="r"><span>Waktu Mulai Persiapan / Bangun<small>(${fmt(c.dep)} − ${c.pr} mnt persiapan)</small></span><b>${fmt(c.wake)} WIB</b></div>`;
 $('alarmHint').textContent=S.alarmOn?'Alarm aktif: berbunyi pukul '+fmt(c.wake)+' (bersiap) dan '+fmt(c.dep)+' (berangkat) selama aplikasi terbuka.':'Notifikasi alarm akan disinkronkan otomatis ke jam bangun '+fmt(c.wake)+' WIB';
 // pilih jadwal
 const sw=$('pickSchedWrap');sw.style.display=S.schedules.length?'block':'none';
 if(S.schedules.length)$('pickSched').innerHTML='<option value="">— pilih kelas —</option>'+S.schedules.map((s,i)=>`<option value="${i}">${DAYS[s.day]} ${s.time} · ${esc(s.subject)}</option>`).join('');
 // kustom
 $('kM').textContent=S.mandi;$('kS').textContent=S.sarapan;$('kP').textContent=S.packing;$('kTotal').textContent='Total '+c.pr+'m';
 $('trGrid').innerHTML=Object.keys(TR).map(k=>`<div class="tr ${S.transport===k?'on':''}" onclick="setTransport('${k}')">${TR[k].i}<b>${TR[k].n}</b>${S.times[k]} mnt</div>`).join('');
 $('trMin').value=S.times[S.transport];
 $('sTarget').textContent=fmt(c.cm)+' WIB';$('sWake').textContent=fmt(c.wake)+' WIB';
 $('sFormula').textContent=`(Persiapan ${c.pr}m + Perjalanan ${c.tr}m${S.macet?' + Buffer Macet 10m':''}${S.sibuk?' + Buffer Sibuk 10m':''}${S.toleransi?' + Toleransi 10m':''}${S.extra?' + Tambahan '+S.extra+'m':''} = ${c.total} menit sebelum kelas)`;
 // profil
 const nm=P('userName');$('avatar').textContent=(nm||'M').trim().charAt(0).toUpperCase();
 $('pCount').textContent=S.schedules.length;$('pPrep').textContent=c.pr+' menit';$('pWake').textContent=fmt(c.wake)+' WIB';
 // rute
 $('rDep').textContent=S.routeMin!=null?fmt(c.dep):'-';
 renderJadwal();renderMundur();
}
function setClass(t){S.classTime=t;save();renderAll()}
$('classTime').addEventListener('input',e=>{if(e.target.value){S.classTime=e.target.value;save();renderAll()}});
$('pickSched').addEventListener('change',e=>{if(e.target.value!==''){S.classTime=S.schedules[+e.target.value].time;save();renderAll()}});

function renderJadwal(){
 const now=new Date(),ti=todayIdx(),mon=new Date(now);mon.setDate(now.getDate()-ti);
 $('dayStrip').innerHTML=DS.map((d,i)=>{const dt=new Date(mon);dt.setDate(mon.getDate()+i);return `<div class="day ${selDay===i?'on':''} ${ti===i?'td':''}" onclick="selDay=${i};renderJadwal()">${d}<b>${dt.getDate()}</b></div>`}).join('');
 const list=S.schedules.map((s,i)=>({...s,i})).filter(s=>s.day===selDay).sort((a,b)=>a.time.localeCompare(b.time));
 const isToday=selDay===ti,tk=dkey(now);
 $('classList').innerHTML=list.length?list.map(s=>{const c=calc(s.time),att=S.attendance.find(a=>a.date===tk&&a.cls===s.subject+s.time);
  return `<div class="card cls"><div class="hd"><span>${s.sks} SKS${s.room?' · '+esc(s.room):''}</span></div>
  <div class="row" style="align-items:flex-start"><div><h3>${esc(s.subject)}</h3><div class="meta">📍 ${esc(s.room||'Ruangan belum diisi')}</div></div><div class="tm">${s.time}<small>s/d ${sksEnd(s.time,s.sks)}</small></div></div>
  <div class="box"><div>BANGUN &amp; MANDI<b>${fmt(c.wake)}</b></div><div>MULAI BERANGKAT<b>${fmt(c.dep)}</b></div><div>BUFFER<b>${c.bf} mnt</b></div></div>
  <div class="act">${isToday?(att?`<span class="tag ${att.status==='ontime'?'ok':'no'}">${att.status==='ontime'?'✓ Tepat waktu':'✕ Terlambat'}</span>`:`<button class="btn sec sm" onclick="mark(${s.i},'ontime')">✓ Hadir tepat waktu</button><button class="btn red sm" onclick="mark(${s.i},'late')">✕ Terlambat</button>`):''}
  <button class="btn sec sm" onclick="useClass(${s.i})">Hitung</button><button class="btn red sm" onclick="delClass(${s.i})" style="margin-left:auto">Hapus</button></div></div>`}).join('')
  :`<div class="card empty">Belum ada kelas di hari ${DAYS[selDay]}.<br>Ketuk <b>+ Tambah Kelas</b> untuk menambahkan.</div>`;
 const last=S.attendance.slice(-6),ok=last.filter(a=>a.status==='ontime').length,pct=last.length?Math.round(ok/last.length*100):0;
 $('perfPct').textContent=last.length?pct+'%':'-';$('donut').style.background=`conic-gradient(var(--green) ${pct*3.6}deg,#e4e6f3 0)`;
 $('perfTxt').textContent=last.length?`${ok} dari ${last.length} sesi kelas hadir sebelum dosen masuk`:'Belum ada catatan kehadiran. Catat dari kartu kelas hari ini.';
 $('perfBars').innerHTML=Array.from({length:6},(_,i)=>`<i class="${last[i]?(last[i].status==='ontime'?'ok':'no'):''}"></i>`).join('');
}
function mark(i,st){const s=S.schedules[i];S.attendance.push({date:dkey(new Date()),cls:s.subject+s.time,status:st});save();renderAll();toast(st==='ontime'?'Mantap, tepat waktu! 🎉':'Dicatat. Semoga besok lebih awal.')}
function useClass(i){S.classTime=S.schedules[i].time;save();nav('kalkulator');toast('Jam masuk diatur ke '+S.classTime)}
function delClass(i){if(!confirm('Hapus kelas ini?'))return;S.schedules.splice(i,1);save();renderAll()}
function openAdd(){$('fDay').value=selDay;$('modal').classList.add('on')}
function closeAdd(){$('modal').classList.remove('on')}
function addClass(){const sub=$('fSubject').value.trim();if(!sub){alert('Isi nama mata kuliah terlebih dahulu.');return}
 if(!$('fTime').value){alert('Isi jam mulai.');return}
 S.schedules.push({subject:sub,day:+$('fDay').value,time:$('fTime').value,room:$('fRoom').value.trim(),sks:+$('fSks').value});
 selDay=+$('fDay').value;save();$('fSubject').value='';$('fRoom').value='';closeAdd();renderAll();toast('Kelas disimpan ✓')}

/* ---------- hitung mundur ---------- */
function steps(c){const a=[];let t=c.wake;
 a.push({k:'bangun',t:'Bangun tidur & minum air putih',s:t,e:t});
 a.push({k:'mandi',t:'Mandi',s:t,e:t+=S.mandi});
 a.push({k:'sarapan',t:'Sarapan & kopi',s:t,e:t+=S.sarapan});
 a.push({k:'tas',t:'Bersiap: ganti baju & cek tas',s:t,e:t+=S.packing});
 a.push({k:'otw',t:'Berangkat menuju kampus',s:c.dep,e:c.dep});return a}
function toggleCk(k){const d=dkey(new Date());S.checks[d]=S.checks[d]||{};S.checks[d][k]=!S.checks[d][k];save();renderMundur()}
let fired={};
function targets(){const c=calc(),now=new Date(),base=new Date(now.getFullYear(),now.getMonth(),now.getDate());
 const mk=(m,off)=>new Date(base.getTime()+(off*1440+m)*60000);let off=0;
 if(now>=mk(c.cm,0))off=1;
 return{c,wake:mk(c.wake,off),dep:mk(c.dep,off),cls:mk(c.cm,off),off,now}}
function renderMundur(){
 if(view!=='mundur')return;
 const T=targets(),c=T.c,now=T.now,st=steps(c),mnow=now.getHours()*60+now.getMinutes()+now.getSeconds()/60+(T.off?1440:0);
 const ck=(S.checks[dkey(now)]||{});
 $('ckList').innerHTML=st.map(s=>{const act=mnow>=s.s&&mnow<(s.e>s.s?s.e:s.s+1);return `<div class="ck ${ck[s.k]?'done':''} ${act&&!ck[s.k]?'now':''}" onclick="toggleCk('${s.k}')"><div class="bx">${ck[s.k]?'✓':''}</div><div><b>${s.t}</b><small>${fmt(s.s)}${s.e>s.s?' – '+fmt(s.e)+' ('+(s.e-s.s)+' mnt)':' WIB'}</small></div></div>`}).join('');
 const nd=st.filter(s=>ck[s.k]).length;$('ckCount').textContent=nd+' / '+st.length+' Selesai';
 // transport
 const tr=TR[S.transport];$('nxIc').textContent=tr.i;$('nxLab').textContent='LANGKAH BERIKUTNYA • '+fmt(c.dep)+' WIB';
 $('nxTitle').textContent='Berangkat naik '+tr.n.replace('Sepeda ','').replace(' Pribadi','');
 $('nxSub').textContent=(S.origin&&S.destination?esc(S.origin)+' → '+esc(S.destination)+' · ':'')+'Estimasi '+c.tr+' menit';
 const pad=S.macet||S.sibuk;$('nxBadge').textContent=pad?'Padat':'Lancar';$('nxBadge').className='badge'+(pad?' y':'');
 $('tgTime').textContent=fmt(c.cm)+' WIB Tepat';
 const nxt=S.schedules.filter(s=>s.time===S.classTime).sort((a,b)=>(a.day-todayIdx()+7)%7-(b.day-todayIdx()+7)%7)[0];
 $('tgSub').textContent=nxt?nxt.subject+(nxt.room?' · '+nxt.room:''):'Kuliah pukul '+S.classTime;
 // countdown
 const set=(tag,time,otw,col)=>{$('rgTag').textContent=tag;$('rgTag').style.color=col||'';$('rgTime').textContent=time;$('rgOtw').textContent=otw};
 const hms=ms=>{const s=Math.max(0,Math.floor(ms/1000));return f2(Math.floor(s/3600))+':'+f2(Math.floor(s%3600/60))+':'+f2(s%60)};
 let prog=0,ph,sub,ic='☀️',pbar=0;
 if(now<T.wake){set('● MENUNGGU WAKTU BANGUN',hms(T.wake-now),'Bangun '+fmt(c.wake)+' · OTW '+fmt(c.dep));ph='Belum waktunya bersiap';sub='Bangun dalam '+hms(T.wake-now);ic='😴';prog=0}
 else if(now<T.dep){set(pad?'● PRAKIRAAN PADAT':'● PRAKIRAAN AMAN',hms(T.dep-now),'OTW '+fmt(c.dep)+' WIB',pad?'#b7791f':'var(--green)');
  prog=(now-T.wake)/(T.dep-T.wake);let cur=st[1];st.forEach(s=>{if(s.e>s.s&&mnow>=s.s)cur=s});
  const rem=Math.max(0,(cur.e-mnow)*60000);ph=cur.t;ic=cur.k==='sarapan'?'☕':cur.k==='tas'?'👕':'🚿';
  sub='Target tuntas dalam '+Math.floor(rem/60000)+' menit '+Math.floor(rem%60000/1000)+' detik';pbar=cur.e>cur.s?Math.min(1,Math.max(0,(mnow-cur.s)/(cur.e-cur.s))):1}
 else{set('● WAKTUNYA BERANGKAT!','00:00:00','Segera OTW · kelas '+fmt(c.cm),'var(--red)');ph='Waktunya Berangkat';sub='Tiba sekitar '+fmt(c.dep+c.tr)+' WIB';ic='🚀';prog=1;pbar=1}
 $('phTitle').textContent=ph;$('phSub').textContent=sub;$('phIc').textContent=ic;$('phBar').style.width=Math.round(pbar*100)+'%';
 $('ringP').style.strokeDashoffset=678.6*(1-Math.min(1,Math.max(0,prog)));
}
function startCountdown(){S.alarmOn=true;save();askNotif();show('mundur');toast('Alarm dipasang untuk '+fmt(calc().wake)+' WIB')}
function setAlarm(v){S.alarmOn=!!v;save();if(v)askNotif();renderAll()}
function askNotif(){try{if('Notification' in window&&Notification.permission==='default')Notification.requestPermission()}catch(e){}}
let actx=null;
function beep(n=3){try{actx=actx||new (window.AudioContext||window.webkitAudioContext)();for(let i=0;i<n;i++){const o=actx.createOscillator(),g=actx.createGain();o.frequency.value=880;o.connect(g);g.connect(actx.destination);const t=actx.currentTime+i*.5;g.gain.setValueAtTime(.0001,t);g.gain.exponentialRampToValueAtTime(.3,t+.03);g.gain.exponentialRampToValueAtTime(.0001,t+.4);o.start(t);o.stop(t+.42)}}catch(e){}}
function testAlarm(){beep(3);toast('🔔 Alarm uji coba dibunyikan')}
function notify(t,b){beep(4);toast('🔔 '+t+' — '+b);try{if('Notification' in window&&Notification.permission==='granted')new Notification(t,{body:b})}catch(e){}}
function goOTW(){const d=dkey(new Date());S.checks[d]=S.checks[d]||{};steps(calc()).forEach(s=>S.checks[d][s.k]=true);save();nav('rute');toast('Selamat jalan! Hitung rute ke kampus 🚀')}
function tick(){
 if(S.alarmOn){const now=new Date(),T=targets(),k=dkey(now);
  [['wake',T.wake,'Waktunya bersiap!','Mulai mandi & bersiap. Berangkat pukul '+fmt(T.c.dep)+' WIB.'],['dep',T.dep,'Waktunya berangkat!','Segera OTW agar tiba sebelum kelas pukul '+fmt(T.c.cm)+' WIB.']].forEach(([n,t,ti,bo])=>{
   const df=now-t,fk=n+k+fmt(T.c.cm);if(df>=0&&df<30000&&!fired[fk]){fired[fk]=1;notify(ti,bo)}})}
 if(view==='mundur')renderMundur();
}
setInterval(tick,1000);

/* ---------- rute ---------- */
let map=null,routeLayer=null,markers=[];
function initMap(){if(map||typeof L==='undefined')return;
 map=L.map('map').setView([-6.9147,107.6098],11);
 const RP={referrerPolicy:'strict-origin-when-cross-origin'};
 const esriS=L.tileLayer('https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/{z}/{y}/{x}',{maxZoom:19,attribution:'Tiles &copy; Esri'}),
  sat=L.tileLayer('https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}',{maxZoom:19,attribution:'Imagery &copy; Esri'}),
  hot=L.tileLayer('https://{s}.tile.openstreetmap.fr/hot/{z}/{x}/{y}.png',{maxZoom:19,subdomains:'abc',attribution:'&copy; OpenStreetMap contributors, tiles by HOT / OSM France'}),
  osm=L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',Object.assign({maxZoom:19,attribution:'&copy; OpenStreetMap contributors'},RP));
 const base={'OpenStreetMap (HOT)':hot,'OpenStreetMap (standar)':osm,'Peta jalan (Esri)':esriS,'Satelit (Esri)':sat};
 (location.protocol==='file:'?esriS:hot).addTo(map);L.control.layers(base,null,{position:'topright'}).addTo(map);
 bindMapClick()}
async function geocode(q){
 const r=await fetch('https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1&countrycodes=id&q='+encodeURIComponent(q),{headers:{'Accept-Language':'id'}});
 if(!r.ok)throw Error('Pencarian lokasi gagal. Coba lagi beberapa saat.');const d=await r.json();
 if(!d.length)throw Error('Lokasi "'+q+'" tidak ditemukan. Tulis alamat lebih lengkap, atau tandai titiknya langsung di peta.');
 return {c:[Number(d[0].lon),Number(d[0].lat)],name:d[0].display_name}}
function clearMap(){if(map){if(routeLayer)map.removeLayer(routeLayer);markers.forEach(m=>map.removeLayer(m))}routeLayer=null;markers=[]}
/* titik manual di peta: pins.o = asal, pins.d = tujuan */
let pins={o:null,d:null},pinMk={o:null,d:null};
function setPin(k,ll){pins[k]=[ll.lng,ll.lat];if(pinMk[k])map.removeLayer(pinMk[k]);
 pinMk[k]=L.marker(ll,{draggable:true,title:k==='o'?'Asal':'Tujuan'}).addTo(map).bindPopup(k==='o'?'Lokasi asal':'Lokasi tujuan');
 pinMk[k].on('dragend',e=>{const p=e.target.getLatLng();pins[k]=[p.lng,p.lat]});
 $(k==='o'?'origin':'destination').value='📍 Titik di peta ('+ll.lat.toFixed(5)+', '+ll.lng.toFixed(5)+')'}
function clearPins(){['o','d'].forEach(k=>{if(pinMk[k]&&map)map.removeLayer(pinMk[k]);pinMk[k]=null;pins[k]=null})}
['origin','destination'].forEach(id=>$(id).addEventListener('input',()=>{const k=id==='origin'?'o':'d';if(pins[k]){if(pinMk[k]&&map)map.removeLayer(pinMk[k]);pinMk[k]=null;pins[k]=null}}));
function bindMapClick(){if(!map||map._cmBound)return;map._cmBound=1;
 map.on('click',e=>{setPin(pins.o?'d':'o',e.latlng);toast(pins.o&&pins.d?'Asal & tujuan sudah ditandai. Tekan "Cari rute & hitung".':'Asal ditandai. Ketuk peta lagi untuk tujuan.')})}
if($('myLoc'))$('myLoc').onclick=()=>{if(!navigator.geolocation){alert('Browser tidak mendukung lokasi.');return}initMap();
 navigator.geolocation.getCurrentPosition(p=>{setPin('o',L.latLng(p.coords.latitude,p.coords.longitude));if(map)map.setView([p.coords.latitude,p.coords.longitude],15);toast('Lokasi asal diatur dari posisimu (akurasi ±'+Math.round(p.coords.accuracy)+' m)')},()=>alert('Tidak bisa mengambil lokasi. Izinkan akses lokasi di browser, atau tandai titik di peta.'),{enableHighAccuracy:true,timeout:15000})};
$('findRoute').onclick=async()=>{
 const a=$('origin').value.trim(),b=$('destination').value.trim();if(!a||!b){alert('Isi lokasi asal dan tujuan, atau tandai keduanya di peta.');return}
 S.origin=a;S.destination=b;save();initMap();
 const btn=$('findRoute'),st=$('routeStatus');btn.disabled=true;btn.textContent='Mencari...';st.style.display='block';st.className='note';st.textContent='Sedang mencari koordinat lokasi dan rute jalan. Mohon tunggu...';
 try{
  let s,e,sn='titik di peta',en='titik di peta';
  if(pins.o)s=pins.o;else{const g=await geocode(a);s=g.c;sn=g.name;await new Promise(r=>setTimeout(r,1100))}
  if(pins.d)e=pins.d;else{const g=await geocode(b);e=g.c;en=g.name}
  const res=await fetch(`https://router.project-osrm.org/route/v1/driving/${s[0]},${s[1]};${e[0]},${e[1]}?overview=full&geometries=geojson`);
  if(!res.ok)throw Error('Server rute sedang tidak merespons. Coba lagi nanti.');const data=await res.json();
  if(data.code!=='Ok'||!data.routes?.length)throw Error('Rute jalan tidak ditemukan untuk lokasi tersebut.');
  const rt=data.routes[0],km=rt.distance/1000,min=Math.round(rt.duration/60);
  S.routeMin=min;S.routeInfo='('+km.toFixed(1)+' km)';save();
  $('rDist').textContent=km.toFixed(1)+' km';$('rDur').textContent=min+' mnt';
  if(map){clearMap();routeLayer=L.geoJSON(rt.geometry,{style:{color:'#4f46e5',weight:6,opacity:.85}}).addTo(map);
   if(!pins.o)markers.push(L.marker([s[1],s[0]]).addTo(map).bindPopup('Lokasi asal'));if(!pins.d)markers.push(L.marker([e[1],e[0]]).addTo(map).bindPopup('Lokasi tujuan'));map.fitBounds(routeLayer.getBounds(),{padding:[30,30]})}
  st.className='note ok';st.innerHTML='Rute ditemukan: <b>'+km.toFixed(1)+' km · '+min+' menit</b>, sudah dipakai di Kalkulator.<br><small>Asal terbaca: '+esc(sn)+'<br>Tujuan terbaca: '+esc(en)+'<br>Kalau lokasi salah, ketuk peta untuk menandai titik yang tepat.</small>';renderAll();
 }catch(err){st.className='note';st.textContent=err.message+' Pastikan koneksi internet aktif.'}
 finally{btn.disabled=false;btn.textContent='Cari rute & hitung'}};
$('clearRoute').onclick=()=>{clearMap();clearPins();$('origin').value='';$('destination').value='';S.routeMin=null;S.routeInfo='';save();$('rDist').textContent='- km';$('rDur').textContent='- mnt';$('routeStatus').style.display='none';renderAll();toast('Kembali memakai estimasi moda transportasi')};

/* ---------- init ---------- */
['userName','campusName','major'].forEach(id=>$(id).value=P(id));
$('origin').value=S.origin||'';$('destination').value=S.destination||'';
renderAll();