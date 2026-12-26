// Login en opslag voor de webversie. Ieder logt in met een eigen account (dat van Voilà mag ook).
// De reis is een gedeelde agenda in Firestore: calendars/{cid} met app:'londen'. Voilà verbergt die.
// Zo gelden de bestaande regels: alleen leden zien de reis, en nieuwe leden komen erbij via een uitnodiging op mailadres.
import {firebaseConfig} from '../config.js';
const FB='https://www.gstatic.com/firebasejs/10.12.2/',V='londen~',$=i=>document.getElementById(i);
const klok=(p,ms)=>Promise.race([p,new Promise((_,n)=>setTimeout(()=>n({code:'timeout'}),ms))]);
const FOUT={'auth/invalid-credential':'Mailadres of wachtwoord klopt niet.','auth/wrong-password':'Mailadres of wachtwoord klopt niet.','auth/user-not-found':'Mailadres of wachtwoord klopt niet.','auth/invalid-email':'Dit is geen geldig mailadres.','auth/email-already-in-use':'Dit mailadres heeft al een account, misschien van Voilà. Kies “Ik heb al een account” en log in met dat wachtwoord.','auth/weak-password':'Kies een wachtwoord van minstens 6 tekens.','auth/network-request-failed':'Geen internet. Probeer het straks opnieuw.','auth/too-many-requests':'Te veel pogingen. Wacht even en probeer opnieuw.','timeout':'Dit duurt te lang. Kijk of je internet hebt en probeer opnieuw.'};
const LIJST=[["Regelen", "Internationaal paspoort nakijken: een identiteitskaart volstaat niet", ""], ["Regelen", "ETA aanvragen, de online reistoelating (£20 per persoon)", "https://www.gov.uk/guidance/apply-for-an-electronic-travel-authorisation-eta"], ["Regelen", "Trein of vlucht boeken", ""], ["Regelen", "Hotel boeken", ""], ["Regelen", "Ziekenfonds of reisverzekering nakijken voor het Verenigd Koninkrijk", ""], ["Regelen", "Roaming nakijken bij je gsm-operator", ""], ["Tickets", "Sky Garden boeken: gratis tickets komen drie weken vooraf vrij", "https://skygarden.london/booking"], ["Tickets", "Musical of show kiezen en boeken", ""], ["Tickets", "Tijdslot nemen voor de gratis musea die we willen zien", ""], ["Tickets", "Schermafdrukken van alle tickets op de gsm zetten", ""], ["Inpakken", "Paspoort", ""], ["Inpakken", "Contactloze bankkaart, elk een eigen kaart voor de metro", ""], ["Inpakken", "Adapter voor Britse stopcontacten (type G)", ""], ["Inpakken", "Oplader en powerbank", ""], ["Inpakken", "Regenjas of paraplu", ""], ["Inpakken", "Schoenen om veel in te wandelen", ""], ["Inpakken", "Medicatie en toiletzak", ""]];

document.body.insertAdjacentHTML('beforeend',`<dialog id="dLogin"><form id="fLogin"><h2 id="lKop"></h2><p id="lUit"></p>
<label>Mailadres<input id="lMail" type="email" required autocomplete="username"></label>
<label>Wachtwoord<input id="lPw" type="password" required minlength="6" autocomplete="current-password"></label>
<p id="lFout" role="alert" style="color:var(--red);font-weight:600" hidden></p>
<div class="row"><button class="pri" id="lOk"></button><button class="sec" type="button" id="lWissel"></button></div>
<button type="button" id="lReset" style="justify-self:start;padding:0;text-decoration:underline">Wachtwoord vergeten</button></form></dialog>
<dialog id="dKies"><div id="kUit"></div><form id="fNieuw"><h2>Nieuwe reis starten</h2><p>Eén van jullie doet dit en nodigt daarna de anderen uit.</p>
<label>Wie gaat er mee?<input id="lWie" placeholder="Namen, met een komma ertussen" autocomplete="off"></label><p id="kFout" role="alert" style="color:var(--red);font-weight:600" hidden></p>
<div class="row"><button class="pri" id="kOk">Reis starten</button></div></form>
<p class="muted" style="margin:16px 0 8px">Is de reis al gestart? Vraag dan om <b id="kMail"></b> uit te nodigen. De uitnodiging verschijnt hier vanzelf.</p>
<button type="button" id="kWeg" style="padding:0;text-decoration:underline">Met een ander account inloggen</button></dialog>`);
for(const d of['dLogin','dKies'])$(d).addEventListener('cancel',e=>e.preventDefault());
let nieuw=false,bezig=false;
function toonModus(){
  $('lKop').textContent=nieuw?'Account maken':'Inloggen';$('lUit').textContent=nieuw?'Uitgenodigd voor de reis? Gebruik het mailadres waarop je bent uitgenodigd.':'Heb je een Voilà-account? Dan kan je daarmee inloggen.';
  $('lOk').textContent=nieuw?'Account maken':'Inloggen';$('lWissel').textContent=nieuw?'Ik heb al een account':'Account maken';$('lReset').hidden=nieuw;$('lFout').hidden=true;$('lPw').autocomplete=nieuw?'new-password':'current-password'}
$('lWissel').onclick=()=>{nieuw=!nieuw;toonModus()};
const zeg=(id,t)=>{$(id).textContent=t;$(id).hidden=!t},fout=e=>FOUT[e?.code]||'Dat lukte niet. Probeer het nog eens.';
toonModus();

try{
  const [App,A,F]=await Promise.all(['app','auth','firestore'].map(x=>import(FB+'firebase-'+x+'.js')));
  // Eigen naam, zodat uitloggen hier je niet uitlogt bij Voilà op hetzelfde toestel.
  const app=App.initializeApp(firebaseConfig,'londen');
  const auth=A.initializeAuth(app,{persistence:[A.indexedDBLocalPersistence,A.browserLocalPersistence]});
  const fs=F.initializeFirestore(app,{localCache:F.persistentLocalCache({tabManager:F.persistentMultipleTabManager()})});
  const kal=F.collection(fs,'calendars'),cal=cid=>F.doc(fs,'calendars',cid),ref=(cid,p)=>F.doc(fs,'calendars',cid,'items',V+p.replace('/','~'));
  const mail=()=>(auth.currentUser?.email||'').toLowerCase(),uid=()=>auth.currentUser.uid;
  let klaar=false,reis=null;

  function open(cid){
    if(klaar)return;klaar=true;for(const d of['dLogin','dKies'])if($(d).open)$(d).close();
    let docs=null;const luis=[],kol=c=>docs.filter(d=>d.id.startsWith(V+c+'~')).map(d=>({id:d.id.slice((V+c+'~').length),data:()=>d.data()}));
    F.onSnapshot(F.collection(fs,'calendars',cid,'items'),s=>{if(s.metadata.fromCache&&s.empty&&navigator.onLine)return;docs=s.docs;luis.forEach(l=>l.f())},e=>luis.forEach(l=>l.fout?.(e)));
    const hoor=(f,fout)=>{luis.push({f,fout});if(docs)f()};
    // Zonder internet wacht Firestore met antwoorden, maar de wijziging staat al op het toestel. Daarom niet wachten.
    const zacht=p=>{p.catch(()=>{const n=$('note');n.hidden=false;n.firstElementChild.textContent='Een wijziging is niet bewaard. Laad de pagina opnieuw.'})};
    window.LONDEN_KLAAR({
      doc:p=>({onSnapshot:(f,e)=>hoor(()=>{const d=docs.find(x=>x.id===V+p.replace('/','~'));f({exists:!!d,data:()=>d?.data()})},e),set:async d=>zacht(F.setDoc(ref(cid,p),JSON.parse(JSON.stringify(d)))),delete:async()=>zacht(F.deleteDoc(ref(cid,p)))}),
      collection:c=>({onSnapshot:(f,e)=>hoor(()=>f({docs:kol(c)}),e)})});
  }

  // Wie doet mee: onderaan het venster Reis.
  $('fTrip').insertAdjacentHTML('afterend',`<form id="fUit" style="margin-top:22px;border-top:1px solid var(--line);padding-top:16px"><h2>Samen plannen</h2><div id="leden"></div>
<label>Vriendin uitnodigen<input id="uMail" type="email" required placeholder="Haar mailadres" autocomplete="off"></label><p id="uUit" class="small" role="status" hidden></p>
<div class="row"><button class="sec" id="uOk">Uitnodigen</button><button type="button" id="uit" style="padding:0;text-decoration:underline">Uitloggen op dit toestel</button></div></form>`);
  function leden(){if(!reis)return;const h=$('leden');h.replaceChildren(...[...Object.values(reis.memberEmails||{}).map(m=>[m,m===mail()?'jij':'doet mee']),...(reis.invites||[]).map(m=>[m,'uitgenodigd'])].map(([m,t])=>{const p=document.createElement('p');p.textContent=m+' ';const k=document.createElement('span');k.className='muted';k.textContent=t;p.append(k);
    if(t==='uitgenodigd'){const b=document.createElement('button');b.type='button';b.textContent='Intrekken';b.style='text-decoration:underline;padding:0 10px';b.onclick=()=>F.updateDoc(cal(reis.id),{invites:F.arrayRemove(m)}).catch(()=>zeg('uUit','Intrekken lukte niet.'));p.append(b)}return p}))}
  $('fUit').onsubmit=async e=>{e.preventDefault();const m=$('uMail').value.trim().toLowerCase();if(!reis)return;
    if(Object.values(reis.memberEmails||{}).includes(m))return zeg('uUit','Zij doet al mee.');
    $('uOk').disabled=true;try{await klok(F.updateDoc(cal(reis.id),{invites:F.arrayUnion(m)}),15000);$('uMail').value='';zeg('uUit','Uitgenodigd. Er gaat geen mail weg: stuur haar zelf de link. Zij maakt een account met '+m+' en drukt op Meedoen.')}catch(x){zeg('uUit',fout(x))}$('uOk').disabled=false};
  const weg=async()=>{await A.signOut(auth);try{['kopie','ik','tab'].forEach(k=>localStorage.removeItem('londen.'+k))}catch(x){}location.reload()};
  $('uit').onclick=weg;$('kWeg').onclick=weg;

  // Na het inloggen: open de reis waar je lid van bent, of toon de uitnodiging of het formulier voor een nieuwe reis.
  let geluisterd=false;
  function naLogin(){
    if(geluisterd)return;geluisterd=true;if($('dLogin').open)$('dLogin').close();$('kMail').textContent=mail();
    F.onSnapshot(F.query(kal,F.where('members','array-contains',uid())),{includeMetadataChanges:true},s=>{
      const l=s.docs.map(d=>({...d.data(),id:d.id,wacht:d.metadata.hasPendingWrites})).filter(c=>c.app==='londen').sort((a,b)=>a.created-b.created);
      if(l.length){reis=l.find(c=>c.id===reis?.id)||l[0];leden();if(!maakt&&!reis.wacht)open(reis.id)} // pas openen als de server weet dat je lid bent
      else if(!s.metadata.fromCache||!navigator.onLine){if(!klaar&&!maakt&&!$('dKies').open)$('dKies').showModal()}
    },()=>{if(!klaar)window.LONDEN_KLAAR(null)});
    F.onSnapshot(F.query(kal,F.where('invites','array-contains',mail())),s=>{
      const l=s.docs.map(d=>({...d.data(),id:d.id})).filter(c=>c.app==='londen');
      $('kUit').replaceChildren(...l.map(c=>{const d=document.createElement('div');d.className='near';d.style.marginBottom='18px';const p=document.createElement('p');p.textContent=(c.ownerEmail||'Iemand')+' nodigt je uit voor de reis naar Londen.';const b=document.createElement('button');b.type='button';b.className='pri';b.textContent='Meedoen';b.style.marginTop='8px';
        b.onclick=async()=>{b.disabled=true;try{await klok(F.updateDoc(cal(c.id),{members:F.arrayUnion(uid()),invites:F.arrayRemove(mail()),['memberEmails.'+uid()]:mail()}),15000)}catch(x){b.disabled=false;zeg('kFout',fout(x))}};d.append(p,b);return d}));
      $('fNieuw').hidden=l.length>0},()=>{});
  }
  let maakt=false;
  $('fNieuw').onsubmit=async e=>{e.preventDefault();if(maakt)return;maakt=true;$('kOk').disabled=true;zeg('kFout','');const c=F.doc(kal);
    try{
      const namen=[...new Set($('lWie').value.split(',').map(x=>x.trim()).filter(Boolean))];
      await klok(F.setDoc(c,{name:'Naar Londen',app:'londen',color:'#C81E2C',owner:uid(),ownerEmail:mail(),members:[uid()],memberEmails:{[uid()]:mail()},invites:[],created:Date.now()}),20000);
      const b=F.writeBatch(fs); // pas na de agenda zelf, want de regels kijken daar wie lid is
      b.set(ref(c.id,'trip/reis'),{start:'2027-02-03',days:4,hotel:'',people:namen.map((name,k)=>({id:'p'+(k+1),name}))});
      LIJST.forEach(([group,text,link],k)=>b.set(ref(c.id,'checks/s'+String(k+1).padStart(2,'0')),{group,text,link,done:false,ord:k+1}));
      try{await klok(b.commit(),20000)}catch(x){await F.deleteDoc(c).catch(()=>{});throw x}
      open(c.id);
    }catch(x){zeg('kFout',fout(x))}finally{maakt=false;$('kOk').disabled=false}};
  $('fLogin').onsubmit=async e=>{e.preventDefault();if(bezig)return;bezig=true;$('lOk').disabled=true;zeg('lFout','');
    try{await klok((nieuw?A.createUserWithEmailAndPassword:A.signInWithEmailAndPassword)(auth,$('lMail').value.trim(),$('lPw').value),20000);naLogin()}catch(x){zeg('lFout',fout(x))}finally{bezig=false;$('lOk').disabled=false}};
  $('lReset').onclick=async()=>{if(!$('lMail').reportValidity())return;try{await A.sendPasswordResetEmail(auth,$('lMail').value.trim());zeg('lFout','Als dit adres een account heeft, komt er een mail om een nieuw wachtwoord te kiezen.')}catch(x){zeg('lFout',fout(x))}};
  await auth.authStateReady();
  if(auth.currentUser)naLogin();else $('dLogin').showModal();
}catch(e){console.error(e);window.LONDEN_KLAAR(null)}
if('serviceWorker' in navigator)navigator.serviceWorker.register('./sw.js').catch(()=>{});
