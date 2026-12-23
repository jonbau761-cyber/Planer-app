"""Macht aus ../planer/index.html die Fassung für die App. Bricht ab, wenn eine Stelle nicht genau einmal vorkommt."""
import base64,os,re,sys
s=open(sys.argv[1],encoding='utf8').read()
# Ältere App-Dateien bekommen unter „Version“ einen Hinweis auf die neue
neuapp=re.search(r'versionName="([^"]+)"',open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'AndroidManifest.xml'),encoding='utf8').read())[1]
def r(a,b):
    global s
    assert s.count(a)==1,(s.count(a),a[:80]); s=s.replace(a,b)
# Cinzel steckt in der Seite selbst: Ein Update liefert nur diese eine Datei, ältere App-Dateien kennen die Schrift nicht.
cinzel=base64.b64encode(open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'fonts/cinzel.woff2'),'rb').read()).decode()
s,n=re.subn(r'<link rel="stylesheet" href="https://fonts[^>]*>\n','',s); assert n==1
r('<style>\n','<style>\n@font-face{font-family:Figtree;src:url(figtree.woff2) format("woff2");font-weight:300 900;font-display:block}\n@font-face{font-family:Cinzel;src:url(data:font/woff2;base64,'+cinzel+') format("woff2");font-weight:600;font-display:block}\n*{-webkit-tap-highlight-color:transparent}\n@media(max-width:759px){body:has(input:not([type=range],[type=color],[type=file]):focus,textarea:focus) nav{display:none}}\n')
r("<script>\n{\n","<script>\nif(!CSS.supports('color','color-mix(in srgb,red,blue)'))document.body.innerHTML='<p style=\"font:18px sans-serif;padding:60px 24px\">Bitte aktualisiere im Play Store „Android System WebView“ und „Chrome“. Danach startet dein Planer.</p>';\n{\nconst APP=window.PlanerApp,STAND="+str(int(sys.argv[3]))+";\n")
r("try{localStorage.setItem(LS,JSON.stringify([...base]))}catch{setStat('Dieser Browser lässt kein Speichern zu. Lade unter „Ich“ eine Sicherung herunter.')}","if(!APP.schreiben(JSON.stringify([...base])))setStat('Speichern hat nicht geklappt. Ist der Handyspeicher voll?');")
r("try{JSON.parse(localStorage.getItem(LS)||'[]').forEach(([k,v])=>base.set(k,v))}catch{}base.forEach","for(const alt of[false,true]){try{JSON.parse(APP.lesen(alt)||'[]').forEach(([k,v])=>base.set(k,v));break}catch{base.clear()}}base.forEach")
r("setTimeout(()=>flush(id),450)","setTimeout(()=>flush(id),120)")
r(" const key=[G.st,"," const bars=[G.bg,G.bg,G.d];if(bars.join()!==barsOld)APP.leisten(...bars),barsOld=bars.join();\n const key=[G.st,")
r("function paint(){","let barsOld='';function paint(){")
r("const copy=(t,m)=>navigator.clipboard.writeText(t).then(()=>toast(m),()=>toast('Kopieren hat nicht geklappt. Markiere den Text von Hand.'));","const copy=(t,m)=>{APP.kopieren(t);toast(m)};")
r("if(dl)try{await dl.save({filename:f,data:backup()})}catch{}else{const a=document.createElement('a');a.href=URL.createObjectURL(new Blob([backup()],{type:'application/json'}));a.download=f;a.click()}","APP.sichern(f,backup())")
r("Sicherung herunterladen</button>","Sicherung speichern</button>")
r("Deine Einträge liegen nur in diesem Browser. Lade ab und zu eine Sicherung herunter.","Deine Einträge liegen nur in dieser App auf deinem Handy. Löschst du die App, sind sie weg. Speichere deshalb ab und zu eine Sicherung.")
r("Beantworte vier Fragen und Claude schlägt dir Ziele, Gewohnheiten und Tageswerte vor. Oder stell alles selbst ein.","Claude fragt dich im Chat nach deinem Jahr und gibt dir einen Einrichtungscode für Ziele, Gewohnheiten und Tageswerte. Oder stell alles selbst ein.")
r('data-v="setup">Fragen beantworten</button>','data-v="setup">Mit Claude einrichten</button>')
r('data-a="copyp">Text kopieren</button>','data-a="copyp">Text kopieren</button><a class="btn" style="justify-self:start;color:inherit;text-decoration:none" href="https://claude.ai/new">Claude öffnen</a>')
r("Am Computer ziehst du sie auf einen Tag.","Tippe eine an, um ihr ein Datum zu geben.")
r("{r:'<claude-share></claude-share>'}","{}")
# Neue Fassungen: siehe Nachschub.java
r("function toast(t,undo){","function toast(t,undo,l='Rückgängig'){");r("'<button data-a=\"undo\">Rückgängig</button>'","`<button data-a=\"undo\">${l}</button>`")
r("+card('bak','Sicherung',","+card('ver','Version',`<p>Version ${esc(APP.version())}, Stand ${new Date(STAND*1000).toLocaleString('de-DE',{day:'numeric',month:'long',year:'numeric',hour:'2-digit',minute:'2-digit'})}</p><p class=\"soft\">Neue Versionen lädt die App beim Öffnen von selbst.</p><button class=\"btn\" style=\"align-self:start\" data-a=\"suchen\">Nach Updates suchen</button>${APP.version()==='"+neuapp+"'?'':'<p>Für die Bildschirmzeit mit allen Apps, die Erinnerungen und die Schwerkraft im Wasserglas brauchst du einmal die App-Datei "+neuapp+". Lade sie und installiere sie über die alte. Deine Einträge bleiben erhalten.</p><a class=\"btn pri\" style=\"align-self:start;text-decoration:none\" href=\"https://github.com/jonbau761-cyber/Planer-app/raw/main/download/mein-planer.apk\">App-Datei laden</a>'}`)\n +card('bak','Sicherung',")
r("const A={\n","const A={\n suchen(){toast('Suche nach Updates …');APP.suchen()},\n")
r("else start(window.claude?.hot?.data??{});\n","""else{let ui0=null,frisch=false;try{ui0=JSON.parse(sessionStorage.ui||'null');frisch=!!sessionStorage.neu;sessionStorage.clear()}catch{}start({ui:ui0});setTimeout(()=>{draw();APP.bereit();if(frisch)toast('Dein Planer ist jetzt auf dem neuesten Stand')})}
let bewegt=false;for(const e of['pointerdown','keydown'])addEventListener(e,()=>bewegt=true,true);
const neuLaden=()=>{flushAll();try{sessionStorage.ui=JSON.stringify(ui);sessionStorage.neu=1}catch{}location.reload()};
/* Nur neu laden, wenn es nicht beim Tippen stört. Sonst kommt die neue Fassung beim nächsten Öffnen. */
window.appNeu=zurueck=>{const tippt=/INPUT|TEXTAREA|SELECT/.test(document.activeElement?.nodeName||'');if(!ui.dlg&&!tippt&&(zurueck||!bewegt))neuLaden();else toast('Eine neue Version ist da',neuLaden,'Laden')};
window.appStand=s=>toast({aktuell:'Du hast schon die neueste Version',offline:'Keine Verbindung. Versuch es später noch einmal.',fehler:'Die Update-Adresse ist gerade nicht erreichbar.',datei:'Für die neueste Version brauchst du einmal eine neue App-Datei.'}[s]||'');
""")
r("if(window.claude?.hot?.ready)","window.appSichern=flushAll;window.appZurueck=()=>{if(ui.dlg){close();return true}if(ui.view!=='heute'||ui.date){ui.date=null;go('heute');return true}return false};\nif(window.claude?.hot?.ready)")
assert 'localStorage.setItem(LS' not in s and 'fonts.google' not in s
open(sys.argv[2],'w',encoding='utf8').write(s)
