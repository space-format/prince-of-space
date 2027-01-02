#!/usr/bin/env python3
"""
Generate build/compare.html — a self-contained, dependency-free diff viewer
for Prince of Space showroom outputs and Spotless external formatter outputs
(Google Java Format, Eclipse JDT, Palantir AOSP, Prettier).

Usage:
    ./gradlew generateCompareHtml

The files it reads, one per Java level, scenario and output, are built by the
same Gradle task under build/showroom-blocks/.
"""

import json
import sys
from pathlib import Path

REPO = Path(__file__).parent.parent
BLOCKS = REPO / "build" / "showroom-blocks"
OUT_FILE = REPO / "build" / "compare.html"

JAVA_LEVELS = sorted((path.name for path in BLOCKS.glob("java*")), key=lambda name: int(name[4:]))
DEFAULT_LEVEL = "java17"
DEFAULT_LEFT = "balanced-closingparen-true"
DEFAULT_RIGHT = "google-java-format"

INTERNAL_CONFIGS = [
    "balanced-closingparen-true",
    "balanced-closingparen-false",
    "narrow-closingparen-true",
    "narrow-closingparen-false",
    "wide-closingparen-true",
    "wide-closingparen-false",
]

# Spotless format names — matches modules/external-compare/build/external-outputs/<slug>/ (see :external-compare)
EXTERNAL_CONFIGS = [
    "google-java-format",
    "eclipse",
    "palantir-aosp",
    "prettier",
]

CONFIGS = INTERNAL_CONFIGS + EXTERNAL_CONFIGS

LABELS = {
    "balanced-closingparen-true":  "Balanced \u00b7 ) on new line",
    "balanced-closingparen-false": "Balanced \u00b7 ) inline",
    "narrow-closingparen-true":    "Narrow \u00b7 ) on new line",
    "narrow-closingparen-false":   "Narrow \u00b7 ) inline",
    "wide-closingparen-true":      "Wide \u00b7 ) on new line",
    "wide-closingparen-false":     "Wide \u00b7 ) inline",
    "google-java-format":          "Spotless: googleJavaFormat().aosp()",
    "eclipse":                     "Spotless: eclipse()",
    "palantir-aosp":               'Spotless: palantirJavaFormat().style("AOSP")',
    "prettier":                    "Spotless: prettier() + prettier-plugin-java",
}


def load_blocks():
    """Each level's scenarios as [folder, number, title, lowest level, [text index per config]]."""
    texts = {}
    views = {}
    missing = [] if JAVA_LEVELS else [BLOCKS]
    for level in JAVA_LEVELS:
        views[level] = []
        for row in (BLOCKS / level / "scenarios.tsv").read_text(encoding="utf-8").splitlines():
            folder, number, since, title = row.split("\t", 3)
            cells = []
            for config in CONFIGS:
                path = BLOCKS / level / folder / f"{config}.java"
                if not path.exists():
                    missing.append(path)
                else:
                    cells.append(texts.setdefault(path.read_text(encoding="utf-8"), len(texts)))
            views[level].append([folder, number, title, int(since), cells])
    if missing:
        for path in missing:
            print(f"ERROR: missing {path}", file=sys.stderr)
        raise SystemExit(1)
    # Most outputs agree on most scenarios, so each distinct block is stored once.
    return {"texts": list(texts), "views": views}


def level_options() -> str:
    return "\n".join(
        f'      <option value="{level}"{" selected" if level == DEFAULT_LEVEL else ""}>Java {level[4:]}</option>'
        for level in JAVA_LEVELS
    )


HTML = r"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Prince of Space — Output Comparison</title>
<style>
*,*::before,*::after{box-sizing:border-box;margin:0;padding:0}
body{font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;
  background:#0d1117;color:#e6edf3;height:100vh;display:flex;flex-direction:column}
header{padding:10px 14px;border-bottom:1px solid #30363d;display:flex;
  align-items:center;gap:12px;flex-wrap:wrap;background:#161b22;flex-shrink:0}
h1{font-size:14px;font-weight:600;color:#f0f6fc;white-space:nowrap}
.controls{display:flex;align-items:center;gap:8px;flex-wrap:wrap;min-width:0;max-width:100%}
label{font-size:12px;color:#8b949e;white-space:nowrap}
select{background:#21262d;border:1px solid #30363d;color:#e6edf3;border-radius:6px;
  padding:4px 8px;font-size:12px;cursor:pointer;outline:none;min-width:0;max-width:100%}
select:focus{border-color:#388bfd}
button{background:#21262d;border:1px solid #30363d;color:#e6edf3;border-radius:6px;
  padding:4px 10px;font:inherit;font-size:12px;cursor:pointer}
button:focus-visible,.pane:focus-visible,h2:focus-visible,a:focus-visible{outline:2px solid #388bfd;outline-offset:-2px}
label input{accent-color:#388bfd;margin:0 5px 0 0;vertical-align:-2px}
select:focus-visible,input:focus-visible{outline:1px solid #388bfd}
.jump{display:flex;align-items:center;gap:8px;min-width:0;max-width:100%}
#jump{width:260px;max-width:100%}
.sep{color:#30363d;font-size:16px;padding:0 2px}
.vs{font-size:12px;color:#8b949e;margin-right:-4px}
.stats{margin-left:auto;font-size:12px;color:#8b949e}
.stats b{color:#e6edf3}
main{display:flex;flex:1;min-height:200px}
.pane{flex:1;position:relative;overflow:auto;min-width:0;scroll-behavior:auto}
.pane+.pane{border-left:2px solid #30363d}
.labels{display:flex;flex-shrink:0;background:#161b22;border-bottom:1px solid #30363d}
.labels div{flex:1;min-width:0;padding:5px 10px;font-size:11px;font-weight:600;color:#8b949e;
  white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.labels div+div{border-left:2px solid #30363d}
table{width:100%;border-collapse:collapse;
  font-family:"SFMono-Regular",Consolas,"Liberation Mono",Menlo,monospace;
  font-size:12px;line-height:1.45}
td{white-space:pre;vertical-align:top}
.ln{width:1%;min-width:38px;padding:0 8px;text-align:right;color:#484f58;
  user-select:none;border-right:1px solid #21262d;background:#0d1117}
.mk{padding:0 0 0 6px;width:1%;min-width:2ch;user-select:none}
.sr{position:absolute;width:1px;height:1px;overflow:hidden;clip-path:inset(50%);white-space:nowrap}
.code{padding:0 10px}
.ph td{opacity:0;pointer-events:none;background:#161b22!important}
.ph .ln{background:#161b22!important}
tr.del{background:#2d1515}
tr.ins{background:#122412}
tr.chg{background:#1f2814}
tr.del .ln{background:#2d1515;color:#f85149}
tr.ins .ln{background:#122412;color:#3fb950}
tr.chg .ln{background:#1f2814;color:#d29922}
.del .mk,.del .code{color:#f85149}
.ins .mk,.ins .code{color:#3fb950}
.chg .mk,.chg .code{color:#e3b341}
.ws::before{content:attr(data-dots);position:absolute;opacity:0.45;pointer-events:none}
tr.sh td{background:#161b22;border-top:1px solid #30363d;border-bottom:1px solid #30363d;padding:5px 10px;
  font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;font-size:12px;font-weight:600;
  color:#f0f6fc}
tr.sh h2{display:inline;font:inherit}
tr.sh .n{color:#8b949e;font-weight:400;margin-left:5px}
tr.sh .d{color:#d29922;font-weight:400;margin-left:5px}
noscript p{padding:14px;font-size:14px;line-height:1.5}
noscript a{color:#58a6ff}
</style>
</head>
<body>
<header>
  <h1>Prince of Space</h1>
  <div class="controls">
    <label for="javaLevel">Java</label>
    <select id="javaLevel">
__LEVEL_OPTIONS__
    </select>
    <span class="sep">|</span>
    <label for="leftCfg">Left</label><select id="leftCfg" aria-label="Left output"></select>
    <span class="vs" aria-hidden="true">vs</span>
    <label for="rightCfg">Right</label><select id="rightCfg" aria-label="Right output"></select>
    <span class="sep">|</span>
    <label><input type="checkbox" id="onlyDiffering">Only scenarios that differ</label>
    <span class="jump"><label for="jump">Jump to</label><select id="jump"></select><button type="button" id="go">Go</button></span>
  </div>
  <div class="stats" role="status" aria-atomic="true">Scenarios <b id="sAll">0</b> &nbsp; Differ <b id="sDif">0</b> &nbsp; Lines that differ <b id="sChg">0</b></div>
</header>
<noscript>
  <style>.controls,.stats,.labels,main{display:none!important}</style>
  <p>This comparison page needs JavaScript. Turn it on, or read the
    <a href="https://space-format.github.io/prince-of-space/output-showcase/" target="_top">Output Showcase</a>.</p>
</noscript>
<div class="labels"><div id="leftLabel"></div><div id="rightLabel"></div></div>
<main>
  <div class="pane" id="leftPane" role="region" tabindex="0"><table id="leftTable"></table></div>
  <div class="pane" id="rightPane" role="region" tabindex="0"><table id="rightTable"></table></div>
</main>
<script>
const DATA=__DATA__;
const LABELS=__LABELS__;
const CONFIGS=__CONFIGS__;
const OURS=__OURS__;

// Populate selects
const lSel=document.getElementById('leftCfg');
const rSel=document.getElementById('rightCfg');
const levelSel=document.getElementById('javaLevel');
const onlyBox=document.getElementById('onlyDiffering');
const jumpSel=document.getElementById('jump');
[[lSel,'__LEFT__'],[rSel,'__RIGHT__']].forEach(([sel,initial])=>{
  [['Prince of Space',true],['Other formatters',false]].forEach(([name,ours])=>{
    const group=document.createElement('optgroup'); group.label=name;
    CONFIGS.filter(c=>OURS.includes(c)===ours).forEach(c=>group.appendChild(new Option(LABELS[c],c)));
    sel.appendChild(group);
  });
  sel.value=initial;
});

// LCS-based line diff. Returns [{type:'eq'|'del'|'ins', a?:number, b?:number}].
// O(N*M) — correct and fast for files up to ~1000 lines each.
function diff(A,B){
  const N=A.length,M=B.length;
  // Flat Uint16Array DP table: dp[i*(M+1)+j] = LCS length of A[0..i-1], B[0..j-1]
  const dp=new Uint16Array((N+1)*(M+1));
  for(let i=1;i<=N;i++){
    const ai=A[i-1];
    const base=i*(M+1);
    const prev=(i-1)*(M+1);
    for(let j=1;j<=M;j++){
      if(ai===B[j-1]) dp[base+j]=dp[prev+j-1]+1;
      else dp[base+j]=dp[prev+j]>dp[base+j-1]?dp[prev+j]:dp[base+j-1];
    }
  }
  // Backtrack
  const edits=[];
  let i=N,j=M;
  while(i>0||j>0){
    if(i>0&&j>0&&A[i-1]===B[j-1]){
      edits.push({type:'eq',a:i-1,b:j-1}); i--; j--;
    } else if(j>0&&(i===0||dp[i*(M+1)+j-1]>=dp[(i-1)*(M+1)+j])){
      edits.push({type:'ins',b:j-1}); j--;
    } else {
      edits.push({type:'del',a:i-1}); i--;
    }
  }
  edits.reverse();
  return edits;
}

// Build paired rows: [{leftLine, rightLine, cls}]
// Adjacent del+ins runs are zipped as 'chg'; leftovers padded with null
function pair(A,B,edits){
  const rows=[];
  let i=0;
  const flush=(dels,ins)=>{
    const n=Math.max(dels.length,ins.length);
    for(let j=0;j<n;j++){
      const l=j<dels.length?dels[j]:null;
      const r=j<ins.length?ins[j]:null;
      rows.push({l,r,cls:l!==null&&r!==null?'chg':l!==null?'del':'ins'});
    }
  };
  let dels=[],ins=[];
  while(i<edits.length){
    const e=edits[i++];
    if(e.type==='eq'){
      flush(dels,ins); dels=[]; ins=[];
      rows.push({l:A[e.a],r:B[e.b],cls:'eq'});
    } else if(e.type==='del') dels.push(A[e.a]);
    else ins.push(B[e.b]);
  }
  flush(dels,ins);
  return rows;
}

// What marks a differing line without color, and the word a screen reader gets for it.
const MARKS={del:['-','Removed'],ins:['+','Added'],chg:['~','Changed']};

function buildRow(text,ln,cls){
  const tr=document.createElement('tr');
  if(cls!=='eq') tr.className=cls;
  if(text===null){tr.className='ph'; tr.setAttribute('aria-hidden','true');}
  const tn=document.createElement('td'); tn.className='ln'; tn.textContent=text!==null?ln:'';
  const tm=document.createElement('td'); tm.className='mk';
  if(text!==null&&cls!=='eq'){
    const [symbol,word]=MARKS[cls];
    const shown=document.createElement('span'); shown.textContent=symbol; shown.setAttribute('aria-hidden','true');
    const said=document.createElement('span'); said.className='sr'; said.textContent=word;
    tm.append(shown,said);
  }
  const tc=document.createElement('td'); tc.className='code'; tc.setAttribute('translate','no');
  if(text===null){
    tc.textContent=' ';
  } else {
    tc.textContent=text;
    // Dots drawn over a differing line's indentation make it readable. The text keeps its real spaces, so
    // copied code and screen readers get those.
    const indent=cls!=='eq'&&text.match(/^ +/);
    if(indent){
      const dots=document.createElement('span'); dots.className='ws'; dots.setAttribute('aria-hidden','true');
      dots.dataset.dots='\u00b7'.repeat(indent[0].length);
      tc.prepend(dots);
    }
  }
  tr.append(tn,tm,tc);
  return tr;
}

// A scenario's heading row. The left pane names a Java version above 8, the right pane how it differs.
function headingRow(number,title,noteClass,note){
  const tr=document.createElement('tr'); tr.className='sh';
  const td=document.createElement('td'); td.colSpan=3;
  const h=document.createElement('h2'); h.tabIndex=-1; h.textContent=number+' \u00b7 '+title;
  const span=document.createElement('span'); span.className=noteClass; span.textContent=note;
  if(note) h.append(' ',span);
  td.appendChild(h); tr.appendChild(td);
  return tr;
}

// Heading rows of the left pane, in the order the "Jump to" list offers them.
let headings=[];

function render(){
  const lKey=lSel.value, rKey=rSel.value;
  const li=CONFIGS.indexOf(lKey), ri=CONFIGS.indexOf(rKey);
  document.getElementById('leftLabel').textContent=LABELS[lKey];
  document.getElementById('rightLabel').textContent=LABELS[rKey];
  document.getElementById('leftPane').setAttribute('aria-label','Left pane: '+LABELS[lKey]);
  document.getElementById('rightPane').setAttribute('aria-label','Right pane: '+LABELS[rKey]);

  const view=DATA.views[levelSel.value];
  const lf=document.createDocumentFragment();
  const rf=document.createDocumentFragment();
  let nDif=0,nChg=0;
  headings=[];
  jumpSel.replaceChildren(new Option('Scenario\u2026',''));

  view.forEach(([folder,number,title,since,cells])=>{
    const lText=DATA.texts[cells[li]], rText=DATA.texts[cells[ri]];
    const A=lText?lText.split('\n'):[], B=rText?rText.split('\n'):[];
    const pairs=pair(A,B,diff(A,B));
    const changed=pairs.filter(p=>p.cls!=='eq').length;
    if(changed){nDif++; nChg+=changed;}
    if(onlyBox.checked&&!changed) return;

    const heading=headingRow(number,title,'n',since>8?'from Java '+since:'');
    heading.dataset.scenario=folder;
    lf.appendChild(heading);
    const other=headingRow(number,title,changed?'d':'n',
      changed?changed+(changed===1?' line differs':' lines differ'):'identical');
    other.dataset.scenario=folder;
    rf.appendChild(other);
    jumpSel.add(new Option((changed?'\u2260 ':'= ')+number+' \u00b7 '+title,headings.length));
    headings.push(heading);

    let ll=0,rl=0;
    pairs.forEach(p=>{
      const lln=p.l!==null?++ll:null;
      const rln=p.r!==null?++rl:null;
      lf.appendChild(buildRow(p.l,lln,p.cls));
      rf.appendChild(buildRow(p.r,rln,p.cls));
    });
  });

  // The counts are a live region: writing only a changed count keeps it quiet otherwise.
  [['sAll',view.length],['sDif',nDif],['sChg',nChg]].forEach(([id,count])=>{
    const shown=document.getElementById(id);
    if(shown.textContent!==String(count)) shown.textContent=count;
  });
  document.getElementById('leftTable').replaceChildren(lf);
  document.getElementById('rightTable').replaceChildren(rf);
  document.getElementById('leftPane').scrollTop=0;
  document.getElementById('rightPane').scrollTop=0;
}

function jump(){
  const heading=headings[jumpSel.value];
  jumpSel.value='';
  if(!heading) return;
  const left=document.getElementById('leftPane');
  const top=heading.getBoundingClientRect().top-left.getBoundingClientRect().top+left.scrollTop;
  left.scrollTop=top;
  document.getElementById('rightPane').scrollTop=top;
  left.scrollLeft=document.getElementById('rightPane').scrollLeft=0;
  // The panes are last on the page. Focusing then brings the heading into view in a page that frames this one.
  window.scrollTo(0,document.documentElement.scrollHeight);
  heading.querySelector('h2').focus();
}

// Synchronized scrolling. Moving one pane makes the other report a scroll of its own, which must not be
// written back: by then the first may have moved on, and writing back would cut a keyboard scroll short.
const followed=new Map();
const position=pane=>pane.scrollTop+' '+pane.scrollLeft;
['leftPane','rightPane'].forEach(id=>{
  const me=document.getElementById(id);
  const other=document.getElementById(id==='leftPane'?'rightPane':'leftPane');
  me.addEventListener('scroll',()=>{
    const echo=followed.get(me)===position(me);
    followed.delete(me);
    if(echo) return;
    const before=position(other);
    other.scrollTop=me.scrollTop;
    other.scrollLeft=me.scrollLeft;
    if(position(other)!==before) followed.set(other,position(other));
  },{passive:true});
});

[levelSel,lSel,rSel,onlyBox].forEach(control=>control.addEventListener('change',render));
// Not on change: a closed list changes on each arrow key.
document.getElementById('go').addEventListener('click',jump);
jumpSel.addEventListener('keydown',event=>{
  if(event.key!=='Enter') return;
  event.preventDefault();
  jump();
});
render();
</script>
</body>
</html>
"""


def generate(data: dict) -> str:
    # Every "<" is escaped so that no source line can close the script element or, with "<!--", keep it open.
    data_json = json.dumps(data, ensure_ascii=False, separators=(",", ":")).replace("<", "\\u003c")
    return (
        HTML
        .replace("__LEVEL_OPTIONS__", level_options())
        .replace("__LABELS__", json.dumps(LABELS, ensure_ascii=False))
        .replace("__CONFIGS__", json.dumps(CONFIGS))
        .replace("__OURS__", json.dumps(INTERNAL_CONFIGS))
        .replace("__LEFT__", DEFAULT_LEFT)
        .replace("__RIGHT__", DEFAULT_RIGHT)
        # Last, so that no source line in the data is taken for a placeholder.
        .replace("__DATA__", data_json)
    )


if __name__ == "__main__":
    data = load_blocks()
    html = generate(data)
    OUT_FILE.parent.mkdir(parents=True, exist_ok=True)
    OUT_FILE.write_text(html, encoding="utf-8")
    size_kb = OUT_FILE.stat().st_size // 1024
    print(f"Generated {OUT_FILE.relative_to(REPO)} ({size_kb} KB)")
