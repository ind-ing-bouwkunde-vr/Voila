// Login en opslag voor de website. Zelfde Firebase-project en zelfde login als Voilà.
// De planner zit in calendars/planner-{uid} met app:'planner' (enkel jij bent lid), elk stuk als {type:'planner',c,i,v}.
// Voilà, de widget en de reisapps tonen die niet. Uit Voilà wordt alleen gelezen, nooit geschreven.
import {firebaseConfig} from '../config.js';
const FB='https://www.gstatic.com/firebasejs/10.12.2/',$=i=>document.getElementById(i),pad=n=>String(n).padStart(2,'0');
const COLS=['goals','months','weeks','mgoals','courses','pots','settings','budgets','habits','trips','wishes'];
const klok=(p,ms)=>Promise.race([p,new Promise((_,n)=>setTimeout(()=>n({code:'timeout'}),ms))]);
const FOUT={'auth/invalid-credential':'Mailadres of wachtwoord klopt niet.','auth/wrong-password':'Mailadres of wachtwoord klopt niet.','auth/user-not-found':'Mailadres of wachtwoord klopt niet.','auth/invalid-email':'Dit is geen geldig mailadres.','auth/network-request-failed':'Geen internet. Probeer het straks opnieuw.','auth/too-many-requests':'Te veel pogingen. Wacht even en probeer opnieuw.','timeout':'Dit duurt te lang. Kijk of je internet hebt en probeer opnieuw.'};
const fout=e=>FOUT[e?.code]||'Dat lukte niet. Probeer het nog eens.';

// Gegevens uit de Claude-versie, in het stuk van de link dat nooit naar een server gaat.
let mee=null;
if(location.hash.startsWith('#overzetten=')){try{sessionStorage.setItem('planner.mee',location.hash.slice(12))}catch{}history.replaceState(null,'',location.pathname)}
try{mee=sessionStorage.getItem('planner.mee')}catch{}
// Een link kan door iedereen gemaakt zijn: laat geen html of vreemde sleutels door.
const schoon=(v,k)=>{if(typeof v==='string'){v=v.slice(0,20000);return k==='id'||k==='pot'?v.replace(/[^\w-]/g,''):v.replace(/</g,'‹').replace(/>/g,'›').replace(/"/g,'”')}
  if(Array.isArray(v))return v.slice(0,2000).map(x=>schoon(x));if(v&&typeof v==='object')return Object.fromEntries(Object.entries(v).filter(([a])=>/^[\w-]{1,60}$/.test(a)&&a!=='__proto__').map(([a,b])=>[a,schoon(b,a)]));
  return typeof v==='number'&&isFinite(v)||typeof v==='boolean'?v:null};
function lees(s){try{const o=JSON.parse(new TextDecoder().decode(Uint8Array.from(atob(s.replace(/-/g,'+').replace(/_/g,'/')),x=>x.charCodeAt(0))));
  return Object.entries(o).map(([p,v])=>[...p.split('/'),schoon(v)]).filter(x=>x.length===3&&COLS.includes(x[0])&&/^[\w-]{1,80}$/.test(x[1])&&x[2]&&typeof x[2]==='object'&&!Array.isArray(x[2])).slice(0,2000)}catch{return[]}}

document.body.insertAdjacentHTML('beforeend',`<dialog id="dLogin" aria-labelledby="lKop"><h2 id="lKop">Welkom</h2><form id="fLogin"><p>Log in met je Voilà-account.</p>
<label>Mailadres<input id="lMail" type="email" required autocomplete="username"></label><label>Wachtwoord<input id="lPw" type="password" required autocomplete="current-password"></label>
<p id="lFout" role="alert" hidden></p><div class="foot"><button type="button" id="lReset">Wachtwoord vergeten</button><button class="main" id="lOk">Inloggen</button></div></form></dialog>
<dialog id="dMee" aria-labelledby="mKop"><h2 id="mKop">Overzetten</h2><form id="fMee"><p id="mUit"></p><p id="mFout" role="alert" hidden></p><div class="foot"><button type="button" id="mNee">Niet nu</button><button class="main" id="mJa">Zet over</button></div></form></dialog>
<p id="uitlog" class="sm" style="text-align:center;padding:0 16px 32px" hidden>Je gebruikt hetzelfde account als in Voilà. <button type="button" id="uit">Uitloggen</button></p>`);
$('dLogin').addEventListener('cancel',e=>e.preventDefault());
const zeg=(i,t)=>{$(i).textContent=t;$(i).hidden=!t};

try{
  const [App,A,F]=await Promise.all(['app','auth','firestore'].map(x=>import(FB+'firebase-'+x+'.js')));
  // Geen eigen naam: zo ben je hier meteen ingelogd als je dat bij Voilà op dit toestel al bent.
  const app=App.initializeApp(firebaseConfig);
  let auth,fs;
  try{auth=A.initializeAuth(app,{persistence:[A.indexedDBLocalPersistence,A.browserLocalPersistence]})}catch{auth=A.getAuth(app)}
  try{fs=F.initializeFirestore(app,{localCache:F.persistentLocalCache({tabManager:F.persistentMultipleTabManager()})})}catch{fs=F.getFirestore(app)}
  const kal=F.collection(fs,'calendars');
  let wie=null;

  function open(uid,cid){
    const items=F.collection(fs,'calendars',cid,'items'),ref=(c,i)=>F.doc(fs,'calendars',cid,'items',c+'~'+i);
    let docs=null;const luis=[],stuur=l=>l.f({docs:docs.filter(d=>d.c===l.c),metadata:{fromCache:false}});
    F.onSnapshot(items,s=>{if(s.metadata.fromCache&&s.empty&&navigator.onLine)return;
      docs=s.docs.map(d=>d.data()).filter(d=>d.type==='planner').map(d=>({c:d.c,id:d.i,data:()=>d.v}));luis.forEach(stuur);vraagMee()},e=>luis.forEach(l=>l.fout?.(e)));
    // Zonder internet wacht Firestore met antwoorden, maar de wijziging staat al op het toestel. Daarom niet wachten.
    const zacht=p=>{p.catch(e=>{console.error(e);dispatchEvent(new Event('nietbewaard'))})};
    const naar=(c,i,v)=>({type:'planner',c,i,v});
    window.PLANNER_KLAAR({doc:p=>{const[c,i]=p.split('/');return{set:async v=>zacht(F.setDoc(ref(c,i),naar(c,i,v))),delete:async()=>zacht(F.deleteDoc(ref(c,i)))}},
      collection:c=>({onSnapshot:(f,e)=>{const l={c,f,fout:e};luis.push(l);if(docs)stuur(l)}})});
    $('uitlog').hidden=false;
    let gevraagd=false;
    function vraagMee(){
      if(!mee||gevraagd)return;gevraagd=true;const heb=new Set(docs.map(d=>d.c+'/'+d.id)),L=lees(mee).filter(([c,i])=>!heb.has(c+'/'+i)),klaar=()=>{mee=null;try{sessionStorage.removeItem('planner.mee')}catch{}$('dMee').close()};
      if(!L.length){mee=null;try{sessionStorage.removeItem('planner.mee')}catch{}return}
      $('mUit').textContent=`Uit je vorige planner ${L.length===1?'komt 1 stuk':`komen ${L.length} stukken`} mee, zoals ${L.filter(x=>x[2].title).slice(0,3).map(x=>x[2].title).join(', ')||'je notities'}. Wat hier al staat, blijft zoals het is.`;
      $('mNee').onclick=klaar;$('fMee').onsubmit=async e=>{e.preventDefault();$('mJa').disabled=true;zeg('mFout','');
        try{for(let n=0;n<L.length;n+=400){const b=F.writeBatch(fs);for(const[c,i,v]of L.slice(n,n+400))b.set(ref(c,i),naar(c,i,v));await klok(b.commit(),20000)}klaar()}catch(x){console.error(x);zeg('mFout',fout(x))}$('mJa').disabled=false};
      $('dMee').showModal()}
  }

  // Deadlines en examens uit Voilà, eigen en gedeelde agenda's. Verborgen agenda's blijven ook hier verborgen.
  function voila(uid){
    const bron={},luis={};let inst={},gedeeld={};
    const meld=()=>{const L=[],vakken=inst.study?.subjects||[],naam=id=>vakken.find(v=>v.id===id)?.name||'',dicht=inst.hidden||[],cats=inst.cats?.length?new Set(inst.cats.map(c=>c.id)):null;
      const ok=t=>{const c=t.cal||'prive';return!dicht.includes(c)&&(!t.cal||!cats||cats.has(c)||gedeeld[c])},dag=d=>/^\d{4}-\d\d-\d\d$/.test(d||'');
      for(const b in bron)for(const t of bron[b]){if(!ok(t))continue;
        if(!t.type&&t.kind!=='les'&&!t.done&&dag(t.deadline))L.push({d:t.deadline,t:t.title||'',s:['Voilà',naam(t.subject)].filter(Boolean).join(', '),vak:naam(t.subject),v:1});
        if(t.type==='event'&&t.ekind==='examen'&&dag(t.date))L.push({d:t.date,t:t.title||'Examen',s:'Examen'+(t.start?' om '+t.start:''),vak:'',v:1,ex:1})}
      // De examendatum van een vak, tenzij dat examen al als activiteit in de agenda staat.
      for(const v of vakken)if(dag(v.examDate)&&!L.some(x=>x.ex&&x.d===v.examDate&&x.t.toLowerCase().includes((v.name||'').toLowerCase())))L.push({d:v.examDate,t:v.name||'Examen',s:'Examen',vak:v.name,v:1,ex:1});
      window.VOILA=L.sort((a,b)=>a.d<b.d?-1:1);dispatchEvent(new Event('voila'))};
    const pak=s=>s.docs.map(d=>d.data()),stil=e=>console.warn('voila',e);
    F.onSnapshot(F.doc(fs,'users',uid),s=>{inst=s.exists()?s.data():{};meld()},stil);
    F.onSnapshot(F.collection(fs,'users',uid,'items'),s=>{bron.me=pak(s);meld()},stil);
    return agendas=>{gedeeld=Object.fromEntries(agendas.filter(c=>!c.app).map(c=>[c.id,1]));
      for(const c in luis)if(!gedeeld[c]){luis[c]();delete luis[c];delete bron[c]}
      for(const c in gedeeld)luis[c]??=F.onSnapshot(F.collection(fs,'calendars',c,'items'),s=>{bron[c]=pak(s);meld()},stil);meld()};
  }

  function binnen(u){
    wie=u.uid;if($('dLogin').open)$('dLogin').close();$('lPw').value='';
    const cid='planner-'+u.uid,mail=(u.email||'').toLowerCase(),agendas=voila(u.uid);let klaar=false,maakt=false;
    F.onSnapshot(F.query(kal,F.where('members','array-contains',u.uid)),{includeMetadataChanges:true},async s=>{
      const l=s.docs.map(d=>({...d.data(),id:d.id,wacht:d.metadata.hasPendingWrites}));agendas(l);if(klaar)return;
      const p=l.find(c=>c.id===cid);
      if(p){if(!p.wacht&&!maakt){klaar=true;open(u.uid,cid)}return}
      if(s.metadata.fromCache||maakt)return;maakt=true; // pas maken als de server zeker zegt dat ze er niet is
      try{await klok(F.setDoc(F.doc(fs,'calendars',cid),{name:'Mijn 2027',app:'planner',color:'#6d2433',owner:u.uid,ownerEmail:mail,members:[u.uid],memberEmails:{[u.uid]:mail},invites:[],created:Date.now()}),20000);klaar=true;open(u.uid,cid)}
      catch(e){console.error(e);window.PLANNER_KLAAR(null)}
    },e=>{console.error(e);if(!klaar)window.PLANNER_KLAAR(null)});
  }
  let bezig=false;
  $('fLogin').onsubmit=async e=>{e.preventDefault();if(bezig)return;bezig=true;$('lOk').disabled=true;zeg('lFout','');
    try{await klok(A.signInWithEmailAndPassword(auth,$('lMail').value.trim(),$('lPw').value),20000)}catch(x){zeg('lFout',fout(x))}bezig=false;$('lOk').disabled=false};
  $('lReset').onclick=async()=>{if(!$('lMail').reportValidity())return;try{await A.sendPasswordResetEmail(auth,$('lMail').value.trim());zeg('lFout','Als dit adres een account heeft, komt er een mail om een nieuw wachtwoord te kiezen.')}catch(x){zeg('lFout',fout(x))}};
  $('uit').onclick=()=>{if($('uit').dataset.zeker)return A.signOut(auth);$('uit').dataset.zeker=1;$('uit').textContent='Ja, log uit, ook bij Voilà op dit toestel'};
  A.onAuthStateChanged(auth,u=>{if(wie&&u?.uid!==wie)return location.reload();if(u){if(!wie)binnen(u)}else if(!$('dLogin').open)$('dLogin').showModal()});
}catch(e){console.error(e);window.PLANNER_KLAAR(null)}
if('serviceWorker' in navigator)navigator.serviceWorker.register('./sw.js').catch(()=>{});
