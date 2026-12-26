// Login en opslag voor de webversie. Jullie drie delen één account; alles staat onder users/{uid}/items,
// zodat de bestaande regels van het Firebase-project volstaan.
import {firebaseConfig} from '../config.js';
const FB='https://www.gstatic.com/firebasejs/10.12.2/',V='londen~',$=i=>document.getElementById(i);
const klok=(p,ms)=>Promise.race([p,new Promise((_,n)=>setTimeout(()=>n({code:'timeout'}),ms))]);
const FOUT={'auth/invalid-credential':'Mailadres of wachtwoord klopt niet.','auth/wrong-password':'Mailadres of wachtwoord klopt niet.','auth/user-not-found':'Mailadres of wachtwoord klopt niet.','auth/invalid-email':'Dit is geen geldig mailadres.','auth/email-already-in-use':'Dit mailadres heeft al een account, misschien van Voilà. Neem voor deze reis een ander adres.','auth/weak-password':'Kies een wachtwoord van minstens 6 tekens.','auth/network-request-failed':'Geen internet. Probeer het straks opnieuw.','auth/too-many-requests':'Te veel pogingen. Wacht even en probeer opnieuw.','timeout':'Dit duurt te lang. Kijk of je internet hebt en probeer opnieuw.','vreemd':'Dit account hoort niet bij de Londen-app. Gebruik de gedeelde login van jullie reis.'};
const LIJST=[["Regelen", "Internationaal paspoort nakijken: een identiteitskaart volstaat niet", ""], ["Regelen", "ETA aanvragen, de online reistoelating (£20 per persoon)", "https://www.gov.uk/guidance/apply-for-an-electronic-travel-authorisation-eta"], ["Regelen", "Trein of vlucht boeken", ""], ["Regelen", "Hotel boeken", ""], ["Regelen", "Ziekenfonds of reisverzekering nakijken voor het Verenigd Koninkrijk", ""], ["Regelen", "Roaming nakijken bij je gsm-operator", ""], ["Tickets", "Sky Garden boeken: gratis tickets komen drie weken vooraf vrij", "https://skygarden.london/booking"], ["Tickets", "Musical of show kiezen en boeken", ""], ["Tickets", "Tijdslot nemen voor de gratis musea die we willen zien", ""], ["Tickets", "Schermafdrukken van alle tickets op de gsm zetten", ""], ["Inpakken", "Paspoort", ""], ["Inpakken", "Contactloze bankkaart, elk een eigen kaart voor de metro", ""], ["Inpakken", "Adapter voor Britse stopcontacten (type G)", ""], ["Inpakken", "Oplader en powerbank", ""], ["Inpakken", "Regenjas of paraplu", ""], ["Inpakken", "Schoenen om veel in te wandelen", ""], ["Inpakken", "Medicatie en toiletzak", ""]];

document.body.insertAdjacentHTML('beforeend',`<dialog id="dLogin"><form id="fLogin"><h2 id="lKop">Inloggen</h2><p id="lUit"></p>
<label>Mailadres<input id="lMail" type="email" required autocomplete="username"></label>
<label>Wachtwoord<input id="lPw" type="password" required minlength="6" autocomplete="current-password"></label>
<label id="lNamen" hidden>Wie gaat er mee?<input id="lWie" placeholder="Namen, met een komma ertussen" autocomplete="off"></label>
<p id="lFout" role="alert" style="color:var(--red);font-weight:600" hidden></p>
<div class="row"><button class="pri" id="lOk">Inloggen</button><button class="sec" type="button" id="lWissel"></button></div>
<button type="button" id="lReset" style="justify-self:start;padding:0;text-decoration:underline">Wachtwoord vergeten</button></form></dialog>`);
$('dLogin').addEventListener('cancel',e=>e.preventDefault());
let nieuw=false,bezig=false;
function toonModus(){
  $('lKop').textContent=nieuw?'Nieuwe reis starten':'Inloggen';
  $('lUit').textContent=nieuw?'Eén van jullie doet dit. Geef daarna het mailadres en het wachtwoord aan de anderen. Kies dus geen wachtwoord dat je elders gebruikt, en neem een ander mailadres dan voor Voilà.':'Gebruik de gedeelde login van jullie reis.';
  $('lNamen').hidden=!nieuw;$('lOk').textContent=nieuw?'Reis starten':'Inloggen';$('lWissel').textContent=nieuw?'Ik heb al een login':'Nieuwe reis starten';$('lReset').hidden=nieuw;$('lFout').hidden=true;$('lPw').autocomplete=nieuw?'new-password':'current-password'}
$('lWissel').onclick=()=>{nieuw=!nieuw;toonModus()};
const fout=e=>{$('lFout').textContent=FOUT[e?.code]||'Dat lukte niet. Probeer het nog eens.';$('lFout').hidden=false};
toonModus();

try{
  const [App,A,F]=await Promise.all(['app','auth','firestore'].map(x=>import(FB+'firebase-'+x+'.js')));
  // Eigen naam, zodat inloggen hier je niet uitlogt bij Voilà op hetzelfde toestel.
  const app=App.initializeApp(firebaseConfig,'londen');
  const auth=A.initializeAuth(app,{persistence:[A.indexedDBLocalPersistence,A.browserLocalPersistence]});
  const fs=F.initializeFirestore(app,{localCache:F.persistentLocalCache({tabManager:F.persistentMultipleTabManager()})});
  const ref=(uid,p)=>F.doc(fs,'users',uid,'items',V+p.replace('/','~'));
  let klaar=false;
  function open(uid){
    if(klaar)return;klaar=true;if($('dLogin').open)$('dLogin').close();
    let docs=null;const luis=[],kol=c=>docs.filter(d=>d.id.startsWith(V+c+'~')).map(d=>({id:d.id.slice((V+c+'~').length),data:()=>d.data()}));
    F.onSnapshot(F.collection(fs,'users',uid,'items'),s=>{if(s.metadata.fromCache&&s.empty&&navigator.onLine)return;docs=s.docs;luis.forEach(l=>l.f())},e=>luis.forEach(l=>l.fout?.(e)));
    const hoor=(f,fout)=>{luis.push({f,fout});if(docs)f()};
    // Zonder internet wacht Firestore met antwoorden, maar de wijziging staat al op het toestel. Daarom niet wachten.
    const zacht=p=>{p.catch(()=>{const n=$('note');n.hidden=false;n.firstElementChild.textContent='Een wijziging is niet bewaard. Laad de pagina opnieuw.'})};
    window.LONDEN_KLAAR({
      doc:p=>({onSnapshot:(f,e)=>hoor(()=>{const d=docs.find(x=>x.id===V+p.replace('/','~'));f({exists:!!d,data:()=>d?.data()})},e),set:async d=>zacht(F.setDoc(ref(uid,p),JSON.parse(JSON.stringify(d)))),delete:async()=>zacht(F.deleteDoc(ref(uid,p)))}),
      collection:c=>({onSnapshot:(f,e)=>hoor(()=>f({docs:kol(c)}),e)})});
  }
  $('fLogin').onsubmit=async e=>{e.preventDefault();if(bezig)return;bezig=true;$('lOk').disabled=true;$('lFout').hidden=true;const m=$('lMail').value.trim(),w=$('lPw').value;
    try{
      if(nieuw){
        const {user}=await klok(A.createUserWithEmailAndPassword(auth,m,w),20000);
        const b=F.writeBatch(fs),namen=[...new Set($('lWie').value.split(',').map(x=>x.trim()).filter(Boolean))];
        b.set(ref(user.uid,'trip/reis'),{start:'',days:3,hotel:'',people:namen.map((name,k)=>({id:'p'+(k+1),name}))});
        LIJST.forEach(([group,text,link],k)=>b.set(ref(user.uid,'checks/s'+String(k+1).padStart(2,'0')),{group,text,link,done:false,ord:k+1}));
        try{await klok(b.commit(),20000)}catch(x){await A.deleteUser(user).catch(()=>{});throw x}
        open(user.uid);
      }else{
        const {user}=await klok(A.signInWithEmailAndPassword(auth,m,w),20000);
        const s=await klok(F.getDoc(ref(user.uid,'trip/reis')),20000).catch(async x=>{await A.signOut(auth);throw x});
        if(!s.exists()){await A.signOut(auth);throw{code:'vreemd'}}
        open(user.uid);
      }
    }catch(x){fout(x)}finally{bezig=false;$('lOk').disabled=false}};
  $('lReset').onclick=async()=>{if(!$('lMail').reportValidity())return;try{await A.sendPasswordResetEmail(auth,$('lMail').value.trim());$('lFout').textContent='Als dit adres een login heeft, komt er een mail om een nieuw wachtwoord te kiezen.';$('lFout').hidden=false}catch(x){fout(x)}};
  $('fTrip').insertAdjacentHTML('beforeend','<button type="button" id="uit" style="justify-self:start;padding:0;text-decoration:underline">Uitloggen op dit toestel</button>');
  $('uit').onclick=async()=>{await A.signOut(auth);try{['kopie','ik','tab'].forEach(k=>localStorage.removeItem('londen.'+k))}catch(x){}location.reload()};
  await auth.authStateReady();
  if(auth.currentUser)open(auth.currentUser.uid);else $('dLogin').showModal();
}catch(e){console.error(e);window.LONDEN_KLAAR(null)}
if('serviceWorker' in navigator)navigator.serviceWorker.register('./sw.js').catch(()=>{});
