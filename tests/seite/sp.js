const {chromium}=require('playwright');const fs=require('fs');const T=__dirname+'/../../bau';fs.mkdirSync(T,{recursive:true});
const src=fs.readFileSync(__dirname+'/../../planer/index.html','utf8').replace('if(window.claude?.hot?.ready)','window.__t={docs,put,patch,setDay,plus,today,ix,skP,skNow,stepOf,recs,parts,groups,backup,ui:()=>ui};if(window.claude?.hot?.ready)');
fs.writeFileSync(T+'/p-sp.html',src);let ok=0,bad=0;const is=(n,a,b)=>{const g=JSON.stringify(a)===JSON.stringify(b);g?ok++:(bad++,console.log('FALSCH',n,'| ist',JSON.stringify(a),'| soll',JSON.stringify(b)))};
(async()=>{const b=await chromium.launch(),errs=[];const c=await b.newContext({locale:'de-DE',timezoneId:'Europe/Berlin',viewport:{width:1280,height:900}});const p=await c.newPage();p.setDefaultTimeout(5000);p.on('pageerror',e=>errs.push(e.message+(e.stack||'').slice(0,300)));
await p.goto('file://'+T+'/p-sp.html#sport');const w=(n=140)=>p.waitForTimeout(n),ev=(f,a)=>p.evaluate(f,a),toast=()=>p.textContent('#toast');await w(300);
is('ansicht',await p.textContent('h1'),'Sport');is('vorschläge',await p.locator('[data-a=exPre]').count(),8);
await p.screenshot({path:T+'/sp-leer.png',fullPage:true});
await p.click('text=Klimmzüge >> nth=0');await w();is('übung angelegt',await ev(()=>__t.ix().exl.map(e=>[e.name,e.art,e.gew])),[['Klimmzüge','w',true]]);
is('vorgabe',await p.inputValue('#s-v'),'8');
// 8 x +20 eintragen: Knöpfe und Tippen
await p.fill('#s-g','20');await p.click('.pri:has-text("Satz eintragen")');await w();is('satz',await p.locator('[data-k=heut] .set').allTextContents(),['8 × +20 kg']);is('erster ist kein rekord',(await toast()).includes('Neuer Rekord'),false);
await p.fill('#s-g','25');await p.click('.pri:has-text("Satz eintragen")');await w();is('erster tag ohne rekord',(await toast()).includes('Neuer Rekord'),false);await p.click('[data-a=undo]');await w();await ev(()=>{const t=__t,d=t.plus(t.today(),-20),e=t.ix().exl[0].id;t.put('l-'+d,{date:d,note:'',sets:[{i:'z1',e,v:8,g:15}]})});await w();await p.fill('#s-g','20');
await p.click('[data-n="s-g"][data-v="2.5"]');await w();is('plus',await p.inputValue('#s-g'),'22.5');await p.click('[data-n="s-v"][data-v="-1"]');await p.click('.pri:has-text("Satz eintragen")');await w();is('rekord',(await toast()).startsWith('Neuer Rekord: 7 × +22,5 kg'),true);
await p.click('.pri:has-text("Satz eintragen")');await w();is('gleicher satz ist kein rekord',(await toast()).startsWith('Eingetragen'),true);is('pokal',await p.locator('[data-k=heut] .set svg').count(),2);
await p.click('[data-a=undo]');await w();is('rückgängig',await p.locator('[data-k=heut] .set').count(),2);
// Bandhilfe
for(let i=0;i<11;i++)await p.click('[data-n="s-g"][data-v="-2.5"]');is('minus',await p.inputValue('#s-g'),'-5');await p.fill('#s-v','12');await p.click('.pri:has-text("Satz eintragen")');await w();is('leichter satz ist kein rekord',(await toast()).startsWith('Eingetragen'),true);is('band',await p.locator('[data-k=heut] .set').last().textContent(),'12 × −5 kg');
// Eigene Übung: halten
await p.click('[data-a=newEx] >> nth=0');await w();await p.fill('#e-title','Ring-<b>Support</b>');await p.selectOption('#e-art','s');await p.selectOption('#e-gew','0');await p.screenshot({path:T+'/sp-dlg.png'});await p.click('#dlg .pri');await w();
is('eigene übung gewählt',await p.textContent('.chip[aria-pressed=true]'),'Ring-<b>Support</b>');is('kein gewicht',await p.locator('#s-g').count(),0);await p.fill('#s-v','35');await p.keyboard.press('Enter');await w();is('sekunden',await p.locator('[data-k=heut] .set').last().textContent(),'35 s');
// Eigene Übung: Zeit
await p.click('[data-a=newEx] >> nth=0');await w();await p.fill('#e-title','100 Liegestütze auf Zeit');await p.selectOption('#e-art','t');await p.click('#dlg .pri');await w();await p.fill('#s-m','4');await p.fill('#s-s','5');await p.click('.pri:has-text("Satz eintragen")');await w();
await p.fill('#s-m','3');await p.fill('#s-s','50');await p.click('.pri:has-text("Satz eintragen")');await w();is('schnellste zeit',await ev(()=>{const t=__t,e=t.ix().exl.find(e=>e.art==='t'),d=t.plus(t.today(),-20),l=t.docs.get('l-'+d);t.patch('l-'+d,{sets:[...l.sets,{i:'z2',e:e.id,v:240,g:0}]});return[t.recs(t.ix().ex[e.id]).main[0].v,t.ix().ex[e.id].sets.map(x=>t.ix().pr.has(x.i))]}),[230,[false,false,true]]);await w();
// Doppelter Name
await p.click('[data-a=newEx] >> nth=0');await w();await p.fill('#e-title','klimmzüge');await p.click('#dlg .pri');await w();is('kein doppel',await ev(()=>__t.ix().exl.length),3);is('wechselt hin',await p.textContent('.chip[aria-pressed=true]'),'Klimmzüge');
// Leer
await p.fill('#s-v','0');await p.click('.pri:has-text("Satz eintragen")');await w();is('null geht nicht',(await toast()).includes('zuerst eine Zahl'),true);
// Älterer Tag
const old=await ev(()=>__t.plus(__t.today(),-9));await p.fill('#s-d',old);await w();await p.fill('#s-v','5');await p.fill('#s-g','25');await p.click('.pri:has-text("Satz eintragen")');await w();is('alter tag',await ev(d=>__t.docs.get('l-'+d).sets.length,old),1);await p.fill('#tnote','Fühlte sich leicht an');await w();is('notiz',await ev(d=>__t.docs.get('l-'+d).note,old),'Fühlte sich leicht an');
// Satz ändern und löschen
await p.click('[data-k=heut] .set');await w();is('dialogwert',[await p.inputValue('#e-v'),await p.inputValue('#e-g')],['5','25']);await p.click('#dlg [data-n="e-g"][data-v="2.5"]');await p.click('#dlg .pri');await w();is('geändert',await p.textContent('[data-k=heut] .set'),'5 × +27,5 kg');
await p.click('[data-k=heut] .set');await w();await p.click('[data-a=ddel]');await w();is('gelöscht',await p.locator('[data-k=heut] .set').count(),0);await p.click('[data-a=undo]');await w();is('wieder da',await p.locator('[data-k=heut] .set').count(),1);
// Rekorde
await ev(()=>{const t=__t,k=t.ix().exl.find(e=>e.name==='Klimmzüge').id;for(let i=1;i<9;i++){const d=t.plus(t.today(),-i*7-9);t.put('l-'+d,{date:d,note:'',sets:[{i:'a'+i,e:k,v:8,g:Math.max(0,20-i*2.5)},{i:'b'+i,e:k,v:5+i%3,g:Math.max(0,22.5-i*2.5)}]})}t.patch('settings',{kg:75})});await w();
await p.click('[data-a=sp][data-v=rekorde]');await w(250);const card=p.locator('.card:has(h2:text-is("Klimmzüge"))');const zeilen=()=>card.locator('.gew tbody tr').evaluateAll(l=>l.map(r=>[...r.cells].slice(0,2).map(c=>c.textContent)));
is('liste je gewicht',await zeilen(),[['−5 kg','12'],['Ohne Gewicht','8'],['+2,5 kg','8'],['+5 kg','8'],['+7,5 kg','8'],['+10 kg','8'],['+12,5 kg','8'],['+15 kg','8'],['+17,5 kg','8'],['+20 kg','8'],['+22,5 kg','7'],['+27,5 kg','5']]);
is('datum',await card.locator('.gew tbody tr').nth(9).locator('td').last().textContent(),'Heute');
is('schätzung ganz unten',await card.locator('.gew tr').last().textContent(),'1 Wiederholunggeschätztes Maximum+45,5 kg'); // (75+20)*(1+8/30)-75=45,33
is('maximum einzeilig und bündig',await card.locator('tfoot .big').evaluate(e=>[e.getClientRects().length,Math.abs(e.getBoundingClientRect().right-e.closest('table').getBoundingClientRect().right)<2]),[1,true]);await ev(()=>__t.patch('settings',{kg:''}));await w();is('ohne körpergewicht',[await card.locator('tfoot').count(),(await card.textContent()).includes('trag unten dein Körpergewicht ein')],[0,true]);await ev(()=>__t.patch('settings',{kg:75}));await w();
{const r=p.locator('.card:has(h2:has-text("Support"))');is('nur körpergewicht: große zahl',[await r.locator('.gew').count(),await r.locator('.rec .big').textContent()],[0,'35 s']);
is('halten mit gewicht',await ev(()=>{const x=(v,g,d)=>({v,g,d,e:'q'});const r=__t.recs({art:'s',gew:true,sets:[x(20,0,'2026-01-01'),x(15,5,'2026-01-02'),x(18,5,'2026-01-03'),x(18,5,'2026-01-04')]});return[r.list.map(y=>[y.g,y.v,y.d]),r.mx]}),[[[0,20,'2026-01-01'],[5,18,'2026-01-03']],null])}
is('kurve',await card.locator('.pt').count(),11);await card.locator('.pt').nth(3).hover();await w();is('tooltip',await card.locator('.pt').nth(3).locator('.tip').evaluate(e=>getComputedStyle(e).opacity),'1');await p.screenshot({path:T+'/sp-rek.png',fullPage:true});
is('html escaped',await p.locator('h2 b').count(),0);
// Übung entfernen, Verlauf behält Namen
await p.locator('.card:has(h2:has-text("Zeit")) [data-a=editEx]').click();await w();is('art fest',await p.locator('#e-art').isDisabled(),true);await p.click('[data-a=ddel]');await w();is('weg',await ev(()=>__t.ix().exl.length),2);await p.click('[data-a=sp][data-v=training]');await p.fill('#s-d',await ev(()=>__t.today()));await w();is('verlauf nennt sie',(await p.textContent('[data-k=heut]')).includes('100 Liegestütze auf Zeit'),true);
await p.screenshot({path:T+'/sp-tr.png',fullPage:true});
// Skills
await p.click('[data-a=sp][data-v=skills]');await w();is('12 skills',await p.locator('[data-a=skAdd]').count(),12);for(const k of['Front Lever','Muscle-up','Handstand']){await p.click(`[data-v="${k}"]`);await w()}is('skills da',await p.locator('.goals h2').allTextContents(),['Front Lever','Muscle-up','Handstand']);
const fl=p.locator('.card:has(h2:text-is("Front Lever"))');is('start 0',await fl.locator('.fx strong').first().textContent(),'0 %');await fl.locator('.tick').nth(1).click();await w();is('ältere mit',await ev(()=>[...__t.docs.values()].find(x=>x.name==='Front Lever').steps.filter(x=>x.am).length),2);
await fl.locator('input[type=number]').fill('9');await p.keyboard.press('Tab');await w();is('fortschritt',Math.round(await ev(()=>__t.skP([...__t.docs.values()].find(x=>x.name==='Front Lever'))*1000)),Math.round((2+.9)/7*1000));
await fl.locator('[data-a=best][data-v="1"]').click();await w();is('stufe geschafft',(await toast()).startsWith('Advanced Tuck geschafft. Weiter mit: Ein Bein gestreckt'),true);is('jetzt',(await fl.locator('.nowb strong').textContent()),'Jetzt: Ein Bein gestreckt');
await p.click('[data-a=undo]');await w();is('undo stufe',(await fl.locator('.nowb strong').textContent()),'Jetzt: Advanced Tuck');
// Tippen einer Zahl über 1. Ziffer hinaus springt nicht zu früh
const mu=p.locator('.card:has(h2:text-is("Muscle-up"))');await mu.locator('input[type=number]').click();await mu.locator('input[type=number]').fill('');await p.keyboard.type('12',{delay:60});is('noch nicht gesprungen',await ev(()=>[...__t.docs.values()].find(x=>x.name==='Muscle-up').steps[0].am),null);await p.keyboard.press('Tab');await w();is('dann doch',await ev(()=>!![...__t.docs.values()].find(x=>x.name==='Muscle-up').steps[0].am),true);
// Eigener Skill
await p.fill('#skill','Hefesto');await p.keyboard.press('Enter');await w();await p.fill('#e-steps','Tiefe Dips, 15 Wdh.\nNegativ 3x\n\nHalten: 10 s\nHefesto');await p.click('#dlg .pri');await w();is('schritte',await ev(()=>[...__t.docs.values()].find(x=>x.name==='Hefesto').steps.map(x=>[x.t,x.z,x.a])),[['Tiefe Dips',15,'w'],['Negativ',3,'w'],['Halten',10,'s'],['Hefesto',0,'w']]);
// Skill-Bearbeitung behält Fortschritt
await fl.locator('[data-a=editSk]').click();await w();const v=await p.inputValue('#e-steps');is('text',v.split('\n')[1],'Tuck, 15 s');await p.fill('#e-steps',v.replace('Tuck, 15 s','Tuck, 20 s')+'\nPull-ups im Front Lever, 1 Wdh.');await p.click('#dlg .pri');await w();is('behalten',await ev(()=>{const s=[...__t.docs.values()].find(x=>x.name==='Front Lever').steps;return[s.length,s[1].z,!!s[1].am,s[2].b]}),[8,20,true,9]);
await w(300);await ev(()=>document.querySelector('#toast').innerHTML='');await p.screenshot({path:T+'/sp-sk.png',fullPage:true});
// Suche, Heute, Woche, Tagesring
await p.click('[data-a=search]');await w();await p.fill('#sq','klimm');await w();is('suche',(await p.textContent('#dlg ul')).includes('Übung, Sport'),true);await p.keyboard.press('Escape');
await p.click('#nav a[href="#heute"]');await w();is('karte heute',(await p.textContent('[data-k=spt]')).includes('1 von 3 Trainings')||(await p.textContent('[data-k=spt]')).includes('2 von 3 Trainings'),true);is('ring legende',(await p.textContent('.leg')).includes('Sport1/1'),true);
await p.click('#nav a[href="#woche"]');await w();is('woche',(await p.textContent('.day.today')).includes('Training'),true);
// Sicherung enthält Training und lädt wieder
const bk=await ev(()=>__t.backup());await p.click('#nav a[href="#ich"]');await w();await p.setInputFiles('#file',{name:'s.json',mimeType:'application/json',buffer:Buffer.from(bk)});await w(300);is('sicherung',await ev(()=>__t.ui().imp.length===__t.docs.size),true);await p.click('[data-a=impno]');
// Aussehen
await p.click('[data-a=stil][data-v=dunkel]');await w();is('dunkel',await ev(()=>document.documentElement.style.colorScheme),'dark');await p.click('summary:has-text("Farbe je Bereich")');await p.locator('#c-sport').fill('#00ffcc');await w();await p.click('#nav a[href="#sport"]');await w();is('eigene farbe',await ev(()=>getComputedStyle(document.documentElement).getPropertyValue('--a-sport').trim()),'#00ffcc');
await p.click('#nav a[href="#ich"]');await p.click('[data-a=lookreset]');await w();is('zurück',await ev(()=>[document.documentElement.style.colorScheme,getComputedStyle(document.documentElement).getPropertyValue('--a-sport').trim()]),['light','#b0281f']);
await w(600);await p.reload();await w(400);is('nach neuladen',await ev(()=>[__t.ix().logs.length>8,__t.ix().exl.length]),[true,2]);
// Handy
const st=await ev(()=>localStorage['mein-planer-v1']);for(const[n,W]of[['390',390],['350',350]]){const m=await(await b.newContext({locale:'de-DE',timezoneId:'Europe/Berlin',viewport:{width:W,height:800},hasTouch:true,isMobile:true})).newPage();m.on('pageerror',e=>errs.push(e.message));await m.addInitScript(x=>localStorage['mein-planer-v1']=x,st);await m.goto('file://'+T+'/p-sp.html#sport');await m.waitForTimeout(250);for(const v of['training','skills','rekorde']){await m.click(`[data-a=sp][data-v=${v}]`);await m.waitForTimeout(150);is('breite '+n+v,await m.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);is('klein '+n+v,await m.evaluate(()=>[...document.querySelectorAll('#main *,#nav *')].filter(e=>e.childNodes.length&&[...e.childNodes].some(c=>c.nodeType===3&&c.textContent.trim())&&parseFloat(getComputedStyle(e).fontSize)<13&&!e.closest('svg')).length),0);if(n==='390')await m.screenshot({path:T+`/sm-${v}.png`,fullPage:true})}}
console.log('sp ok',ok,'falsch',bad,'FEHLER',errs.length,[...new Set(errs)].slice(0,5));await b.close()})().catch(e=>{console.log('ABBRUCH',e.message.slice(0,500),'ok',ok,'falsch',bad);process.exit(1)});
