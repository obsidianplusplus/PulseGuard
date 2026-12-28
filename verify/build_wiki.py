"""Build PulseGuard's self-contained bilingual wiki. Requires Python 3.10+, standard library only.

Usage: python build.py PATH_TO_MARKDOWN_ROOT PATH_TO_WIKI.HTML
The input has parallel zh-CN and en folders, a home.md, and optionally order.txt.
Use a first-level title and matching section order in both languages.
"""
from __future__ import annotations

import argparse
import base64
from dataclasses import dataclass
import hashlib
from html import escape, unescape
from pathlib import Path
import posixpath
import re
import sys
import unicodedata
from urllib.parse import unquote, urlsplit

VERSION = "7.1.0"
LANGS = ("zh-CN", "en")
WARNINGS: set[str] = set()
ICON = {
    'menu':'M4 6h16M4 12h16M4 18h16',
    'close':'m6 6 12 12M18 6 6 18',
    'search':'M17.5 10.5a7 7 0 1 1-14 0 7 7 0 0 1 14 0Zm-2.1 4.9 5.5 5.5',
    'sun':'M16 12a4 4 0 1 1-8 0 4 4 0 0 1 8 0ZM12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19M5 19l1.5-1.5m11-11L19 5',
    'moon':'M20.8 14A9 9 0 0 1 10 3.2 9 9 0 1 0 20.8 14Z',
    'copy':'M9 9h11v12H9zM5 16H3V3h11v2',
    'check':'m4 12 5 5L20 6',
    'book':'M12 6C10 4 5 4 2 5v14c3-1 8-1 10 1 2-2 7-2 10-1V5c-3-1-8-1-10 1Zm0 0v14',
    'document':'M5 3h9l5 5v13H5zM14 3v6h5M9 13h6m-6 4h4',
    'server':'M3 4h18v6H3zM3 14h18v6H3zM7 7h.5M7 17h.5',
    'grid':'M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z',
    'switch':'M3 7h4m4 0h10M3 17h10m4 0h4M11 7a2 2 0 1 1-4 0 2 2 0 0 1 4 0Zm6 10a2 2 0 1 1-4 0 2 2 0 0 1 4 0Z',
    'terminal':'m4 5 7 7-7 7m10-1h6',
    'cube':'m12 2 9 5v10l-9 5-9-5V7l9-5Zm0 20V12m9-5-9 5-9-5',
    'layers':'m12 3 10 5-10 5L2 8zM2 12l10 5 10-5M2 16l10 5 10-5',
    'pulse':'M2 12h5l3-8 4 16 3-8h5',
    'shield':'m12 2 8 3v7q0 6-8 10Q4 18 4 12V5zM8 12l3 3 5-6',
    'faq':'M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0ZM9 9a3 3 0 1 1 4 3q-1 .5-1 2m0 3h.01',
    'link':'m10 14 4-4m-5 1 5-6a4 4 0 0 1 6 6l-3 3m-2-1-5 6a4 4 0 0 1-6-6l3-3',
    'prev':'M4 12h16M10 6l-6 6 6 6',
    'next':'M4 12h16M14 6l6 6-6 6',
    'top':'M12 4v16M6 10l6-6 6 6',
    'external':'M8 16 17 7M8 7h9v9',
    'list':'M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01',
}
def icon(name):
    return f'<svg class="i i-{name}" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" focusable="false" aria-hidden="true"><path d="{ICON[name]}"/></svg>'

def nav_icon(key):
    for token, symbol in (('home|intro|start','book'),('setup|install|update|migrat|quick','server'),
                          ('config|option|setting|tuning','switch'),('feature|overview|module','grid'),
                          ('chunk|generat|world|decor','cube'),('engine|core|native|paper|patch|agent|intern','layers'),
                          ('command|api|cli|develop|build','terminal'),('compat|safe|secur|permiss','shield'),
                          ('test|bench|monitor|optim|princip|perform|profi|measure','pulse'),('faq|trouble','faq')):
        if re.search(token,key,re.I):
            return icon(symbol)
    return icon('document')

def landscape():
    heights=[[0,0,1,1,0,0,0],[0,1,1,2,1,0,0],[0,1,2,4,3,1,0],[0,1,4,6,3,1,0],
             [0,2,3,2,2,1,0],[0,1,1,1,1,0,0],[0,0,0,0,0,0,0]]
    paths=[]
    for i,row in enumerate(heights):
        for j,h in enumerate(row):
            x=175+(i-j)*24
            y=31+(i+j)*12
            depth=h*11
            if h:
                paths.append(f'<path d="M{x-23} {y-depth}l23 11.5v{depth}l-23 -11.5Z" fill="var(--cube-l)"/>')
                paths.append(f'<path d="M{x+23} {y-depth}l-23 11.5v{depth}l23 -11.5Z" fill="var(--cube-r)"/>')
            hue='var(--cube-top)' if h>=4 else 'var(--cube-f)' if h else 'none'
            paths.append(f'<path d="M{x-23} {y-depth}l23 -11.5 23 11.5-23 11.5Z" fill="{hue}"/>')
    return '<svg class="land" viewBox="0 0 350 205" aria-hidden="true" focusable="false" stroke="var(--edge)" stroke-width=".9" stroke-linejoin="round">'+''.join(paths)+'</svg>'

def simple(text):
    """Plain labels for navigation and search."""
    text=re.sub(r'\[([^\]]+)\]\([^\s]+\)',r'\1',text)
    return unescape(text.replace('**','').replace('`','').strip())

def slug(text):
    return ''.join(ch for ch in simple(text).lower()
                   if ch in '-_ ' or unicodedata.category(ch)[0] in 'LMN').replace(' ','-')

FENCE=re.compile(r'^ {0,3}(`{3,}|~{3,})\s*(.*)$')
HEADING=re.compile(r'^(#{1,6})\s+(.+)$')
LIST=re.compile(r'^(\s*)([-*+]|\d+[.)])\s+(.+)$')
INLINE=re.compile(r'(?P<code>`+)(?P<literal>.+?)(?P=code)|(?P<link>\[(?P<label>[^\]]+)\]\((?P<url>(?:[^()\s]|\([^()\s]*\))+)(?: +"[^"]*")?\))|\*\*(?P<strong>.+?)\*\*|(?<!\*)\*(?P<em>[^*]+?)\*(?!\*)|\\(?P<escaped>[\\[\]_*`|])')
def cells(line):
    m=line.strip().removeprefix('|').removesuffix('|')
    return [''.join(v).replace(r'\|','|').strip() for v in _cell_parts(m)]

def _cell_parts(text):
    part=[]
    for match in re.finditer(r'`[^`]*`|\\\||[^|`\\]+|.',text):
        if match[0]=='|':
            yield part
            part=[]
        else: part.append(match[0])
    yield part

def table_start(lines,i):
    return i+1<len(lines) and '|' in lines[i] and '|' in lines[i+1] and all(
        re.fullmatch(':?-{1,}:?',s) for s in cells(lines[i+1]))

def blocks(text):
    lines=text.splitlines()
    i=0
    while i<len(lines):
        row=lines[i].rstrip()
        i+=1
        if not row.strip(): continue
        if m:=FENCE.match(row):
            end=re.compile(r'^ {0,3}'+re.escape(m[1][0])+'{'+str(len(m[1]))+r',}\s*$')
            start=i
            while i<len(lines) and not end.match(lines[i]): i+=1
            if i==len(lines): raise ValueError(f'unclosed code fence at line {start}')
            yield 'code',(m[2].strip(),'\n'.join(lines[start:i]))
            i+=1
        elif m:=HEADING.match(row):
            yield 'heading',(len(m[1]),m[2].strip())
        elif table_start(lines,i-1):
            head=cells(row)
            styles=cells(lines[i])
            if len(styles)!=len(head):raise ValueError(f'table heading mismatch at line {i}')
            i+=1
            rows=[]
            while i<len(lines) and '|' in lines[i] and not FENCE.match(lines[i]) and not HEADING.match(lines[i]):
                parts=cells(lines[i])
                if len(parts)!=len(head):raise ValueError(f'table row length at line {i+1} differs from {len(head)} columns')
                rows.append(parts)
                i+=1
            yield 'table',(head,styles,rows)
        elif row.startswith('>'):
            group=[row[1:].lstrip()]
            while i<len(lines) and lines[i].startswith('>'):
                group.append(lines[i][1:].lstrip());i+=1
            yield 'quote',group
        elif LIST.match(row):
            group=[LIST.match(row).groups()]
            while i<len(lines):
                if m:=LIST.match(lines[i]):group.append(m.groups());i+=1
                elif not lines[i].strip() and i+1<len(lines) and LIST.match(lines[i+1]):i+=1
                elif lines[i].startswith('  ') and lines[i].strip() and not FENCE.match(lines[i]):
                    prefix,num,t=group[-1];group[-1]=(prefix,num,t+' '+lines[i].strip());i+=1
                else: break
            yield 'list',group
        elif re.fullmatch(r'(?:-|\*|_){3,}',row):yield 'rule',''
        elif row.strip().startswith('<!--') and row.strip().endswith('-->'):continue
        else:
            para=[row]
            while i<len(lines) and lines[i].strip() and not (FENCE.match(lines[i]) or HEADING.match(lines[i]) or LIST.match(lines[i]) or table_start(lines,i) or lines[i].startswith('>')):
                para.append(lines[i]);i+=1
            yield 'para',' '.join(para).strip()

@dataclass
class Page:
    lang: str
    key: str
    title: str
    parts: list
    labels: list
    anchor: dict

    @property
    def route(self): return self.lang+'/'+self.key
    def t(self,cn,en): return cn if self.lang=='zh-CN' else en

    @classmethod
    def load(cls,path):
        try:
            text=path.read_text(encoding='utf-8-sig')
            # On GitHub a pair of language links is useful. The offline site has
            # a persistent switch that also keeps the current section in view.
            text=re.sub(r'(?mi)^\[(?:中文|简体中文|Chinese|zh-CN)\]\([^)]+\)\s*[·|/]\s*\[(?:English|en)\]\([^)]+\)[ \t]*$', '',text,count=1)
            parts=list(blocks(text))
            if not parts or parts[0][0]!='heading' or parts[0][1][0]!=1:
                raise ValueError('first block must be # Title')
            title=simple(parts[0][1][1]);labels=[];anchors={slug(title):''}
            for block,data in parts[1:]:
                if block!='heading':continue
                level,text=data
                if level==1:raise ValueError('use only one # heading in each file')
                target='s'+str(len(labels)+1)
                base=slug(text);id_=base;n=0
                while id_ in anchors:n+=1;id_=f'{base}-{n}'
                labels.append((target,level,simple(text)))
                anchors[id_]=target
            return cls(path.parent.name,path.stem,title,parts[1:],labels,anchors)
        except ValueError as e:raise ValueError(f'{path}: {e}') from e


class Render:
    def __init__(self,page,pages):
        self.p=page
        self.pages=pages
        self.t=page.t

    def url(self,raw,label):
        link=urlsplit(unescape(raw))
        if link.scheme.lower() in ('https','http') and link.netloc:
            return f'<a href="{escape(raw,quote=True)}" rel="noopener noreferrer" target="_blank">{label}{icon("external")}</a>'
        if link.scheme or link.netloc or '\\' in link.path:
            raise ValueError(f'{self.p.route}: unsupported link {raw}')
        path=unquote(link.path)
        frag=unquote(link.fragment)
        route=self.p.route
        if path:
            norm=posixpath.normpath(posixpath.join(self.p.lang,path))
            route=norm.removesuffix('.md')
            base=posixpath.basename(route).lower()
            if base in ('readme','readme.zh-cn','readme.en'):
                lang='zh-CN' if base.endswith('zh-cn') else 'en' if base.endswith('.en') else self.p.lang
                route=lang+'/home'
        if route not in self.pages:
            WARNINGS.add(f'{self.p.route}: not included in offline site: {raw}')
            return label
        if frag:
            dest=self.pages[route]
            target=dest.anchor.get(frag,dest.anchor.get(slug(frag)))
            if target is None:
                WARNINGS.add(f'{self.p.route}: unresolved anchor {raw}')
            if target:route+='/'+target
        return f'<a href="#{route}">{label}</a>'

    def inline(self,text,depth=0):
        if depth>=3:return escape(text)
        out=[];last=0
        for m in INLINE.finditer(text):
            out.append(escape(text[last:m.start()]))
            if m['code']:out.append('<code>'+escape(m['literal'])+'</code>')
            elif m['link']:out.append(self.url(m['url'],self.inline(m['label'],depth+1)))
            elif m['strong']:out.append('<strong>'+self.inline(m['strong'],depth+1)+'</strong>')
            elif m['em']:out.append('<em>'+self.inline(m['em'],depth+1)+'</em>')
            else:out.append(escape(m['escaped']))
            last=m.end()
        out.append(escape(text[last:]))
        return ''.join(out)

    def listing(self,group):
        def indent(i):return len(group[i][0].expandtabs(4))
        def ordered(i):return group[i][1][0].isdigit()
        def rec(i):
            depth=indent(i);ol=ordered(i)
            tag='ol' if ol else 'ul'
            start=f' start="{int(group[i][1][:-1])}"' if ol else ''
            out=[f'<{tag}{start}>']
            while i<len(group) and indent(i)==depth and ordered(i)==ol:
                out.append('<li>'+self.inline(group[i][2]))
                i+=1
                while i<len(group) and indent(i)>depth:
                    child,i=rec(i);out.append(child)
                out.append('</li>')
            return ''.join(out)+f'</{tag}>',i
        rows=[];i=0
        while i<len(group):
            html,i=rec(i);rows.append(html)
        return ''.join(rows)

    def body(self):
        p=self.p
        h=0
        for index,(kind,data) in enumerate(p.parts):
            if kind=='heading':
                level,txt=data
                target=p.route+'/'+p.labels[h][0];h+=1
                label=escape(self.t('链接到','Link to')+' '+simple(txt))
                yield (f'<h{level} id="{target}" tabindex="-1"><a class="hash" href="#{target}" '
                       f'aria-label="{label}">{icon("link")}</a>{self.inline(txt)}</h{level}>')
            if kind=='para':
                lead=' class="lead"' if index==0 else ''
                yield f'<p{lead}>'+self.inline(data)+'</p>'
            if kind=='list':yield self.listing(data)
            if kind=='code':
                language,txt=data
                title=escape(language) or self.t('代码','Code')
                copy=self.t('复制','Copy')
                yield (f'<div class="sample"><div class="bar"><span>{title}</span><button type="button" '
                       f'class="copy tool" data-copy>{icon("copy")}{icon("check")}<span>{copy}</span></button></div>'
                       f'<pre tabindex="0" aria-label="{title}"><code>{escape(txt)}</code></pre></div>')
            if kind=='table':
                head,styles,rows=data
                attr=[' class="mid"' if s.startswith(':') and s.endswith(':') else ' class="num"' if s.endswith(':') else '' for s in styles]
                cap=escape(self.t('数据表','Table')+' · '+simple(head[0]))
                yield f'<div class="table-wrap" role="region" tabindex="0" aria-label="{cap}"><table><thead><tr>'
                yield ''.join(f'<th scope="col"{a}>{self.inline(v)}</th>' for a,v in zip(attr,head))+'</tr></thead><tbody>'
                for r in rows:yield '<tr>'+''.join(f'<td{a}>{self.inline(v)}</td>' for a,v in zip(attr,r))+'</tr>'
                yield '</tbody></table></div>'
            if kind=='quote':
                typ='info';prefix=''
                if m:=re.fullmatch(r'\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)\]',data[0],re.I):
                    k=m[1].upper()
                    label={'NOTE':'说明','TIP':'提示','IMPORTANT':'重要','WARNING':'注意','CAUTION':'警告'}[k]
                    typ='warn' if k in ('WARNING','CAUTION') else 'info'
                    prefix='<strong>'+self.t(label,k.capitalize())+'</strong>'
                    data=data[1:]
                yield '<blockquote class="'+typ+'">'+prefix+'<p>'+'<br>'.join(self.inline(x) for x in data)+'</p></blockquote>'
            if kind=='rule':yield '<hr>'

    def article(self,order):
        p=self.p;t=self.t
        i=order.index(p.key)
        root=p.key=='home'
        n=f'{i+1:02d}'
        toc=''.join(f'<a class="level{level}" href="#{p.route}/{id_}">{escape(label)}</a>' for id_,level,label in p.labels)
        top=t('回到顶部','Back to top')
        onpage=t('本页目录','On this page')
        nav=t('章节导航','Guide navigation')
        yield f'<article lang="{p.lang}" data-page="{p.route}" data-name="{escape(p.title)}" id="{p.route}"><div class="article-inner">'
        if root:
            yield f'<div class="hero">{landscape()}<div class="hero-inner"><div class="eyebrow">Paper · 1.21.11 – 26.4.1</div><h1 tabindex="-1">{escape(p.title)}</h1></div></div>'
        else:
            yield f'<div class="crumb"><a href="#{p.lang}/home">PulseGuard Wiki</a><span>/</span><span>{n}</span></div><h1 tabindex="-1">{escape(p.title)}</h1>'
        if toc:
            yield f'<details class="compact-toc"><summary>{icon("list")}{onpage}</summary><nav>{toc}</nav></details>'
        yield '<div class="prose">'
        yield from self.body()
        yield f'</div><nav class="pager" aria-label="{nav}">'
        for delta,tag,label in ((-1,'prev',t('上一页','Previous')),(1,'next',t('下一页','Next'))):
            if 0<=i+delta<len(order):
                adj=self.pages[p.lang+'/'+order[i+delta]]
                yield f'<a class="{tag}" href="#{adj.route}"><span>{icon(tag)}{label}</span>{escape(adj.title)}</a>'
        yield '</nav></div>'
        yield '<aside class="toc">'
        if toc:yield f'<span class="kicker">{onpage}</span><nav aria-label="{onpage}">{toc}</nav>'
        yield f'<a href="#{p.route}" class="up">{icon("top")}{top}</a></aside></article>'

def brand():
    return '''<svg class="brand" viewBox="0 0 40 40" width="36" height="36" fill="none" aria-hidden="true">
    <path d="m20 1 16 8v13c0 7-8 13-16 17C12 35 4 29 4 22V9z" fill="var(--logo)"/>
    <path d="m4 9 16 8 16-8-16-8z" fill="var(--logo-top)"/>
    <path d="m20 17 16-8v13c0 7-8 13-16 17Z" fill="var(--logo-side)"/>
    <path d="M7.5 21h6l3-7 5.5 14 4.5-10.5L29 21h3.5" stroke="#fff" stroke-width="2.55" stroke-linecap="round" stroke-linejoin="round"/>
    </svg>'''

def ui(pages,order):
    yield f'''<a href="#main" id="skip" class="skip tool">跳到正文</a>
    <header id="top"><div class="mast">
    <button id="hamburger" class="iconbtn tool" aria-controls="sidebar" aria-expanded="false" aria-label="目录">{icon("menu")}</button>
    <a class="wordmark" id="brand" href="#zh-CN/home">{brand()}<span>PulseGuard</span><b>v{VERSION}</b></a>
    <button id="finder" class="tool" aria-haspopup="dialog" aria-label="搜索文档">{icon("search")}<span>搜索文档</span><kbd>Ctrl K</kbd></button>
    <div class="tools tool"><div role="group" class="langs" id="langs" aria-label="文档语言">
    <button data-lang="zh-CN" lang="zh-CN" title="简体中文">中文</button>
    <button data-lang="en" lang="en" title="English">EN</button>
    </div>
    <button class="iconbtn" id="theme" aria-label="切换明暗模式">{icon("sun")}{icon("moon")}</button>
    </div></div></header>
    <div id="shade" hidden></div><div class="layout">
    <div id="sidebar"><div class="navrail">'''
    for lang in LANGS:
        t=pages[f'{lang}/home'].t
        label=t('使用指南','Documentation')
        yield f'<nav lang="{lang}" aria-label="{label}"><p class="kicker">{label}</p>'
        for i,key in enumerate(order):
            page=pages[f'{lang}/{key}']
            title=t('概览','Overview') if key=='home' else page.title
            yield f'<a href="#{page.route}">{nav_icon(key)}<span>{escape(title)}</span></a>'
        yield f'</nav>'
    yield f'''</div><div class="imprint">{icon("server")}<span>Paper<br><strong>1.21.11 – 26.4.1</strong></span></div></div>
    <main id="main" tabindex="-1">'''
    for page in pages.values():
        yield from Render(page,pages).article(order)
    yield f'''</main></div>
    <dialog id="dialog" aria-label="搜索文档">
    <div class="inputrow">{icon("search")}<input type="search" id="query" maxlength="180" autocomplete="off" autocapitalize="off" spellcheck="false"
    role="combobox" aria-controls="results" aria-expanded="true" aria-label="搜索文档" />
    <button id="cancel" class="iconbtn" aria-label="关闭">{icon("close")}</button></div>
    <div id="count" role="status"></div>
    <div id="results" role="listbox" aria-label="搜索结果"></div>
    <div id="hint"></div></dialog>
    <span id="notice" class="sr" role="status" aria-live="polite"></span>'''


CSS=r"""
:root{color-scheme:light;--bg:#fff;--surface:#f6f8f9;--subtle:#eff3f5;--ink:#142a30;--muted:#53686f;--soft:#566d73;--line:#dbe4e6;
--accent:#046d5c;--mint:#e5f6f1;--mark:#fff0b8;--warm:#fff7e6;--warn:#a46006;--edge:#7cbdad;--cube-f:#dbf4ee;--cube-l:#86d2c1;--cube-r:#5bb8a1;--cube-top:#a7efd7;
--logo:#167867;--logo-top:#31b292;--logo-side:#085749;--head:69px;--frame:1512px;--gutter:clamp(20px,3.6vw,62px);--rail:238px;--toc:202px;
--mono:"SFMono-Regular",Consolas,"Liberation Mono","Microsoft YaHei UI",monospace}
:root.dark{color-scheme:dark;--bg:#10191c;--surface:#152125;--subtle:#1c2d32;--ink:#e6f0f2;--muted:#a2b8bf;--soft:#9bb2bb;--line:#2e4044;
--accent:#6ce3c4;--mint:#153931;--mark:#6d5009;--warm:#332817;--warn:#f4b14c;--edge:#28785f;--cube-f:#245747;--cube-l:#32876f;--cube-r:#1b654f;--cube-top:#51bb98;
--logo:#1c8d75;--logo-top:#36b997;--logo-side:#167662}
*{box-sizing:border-box}
html{scroll-padding-top:calc(var(--head) + 20px);text-size-adjust:100%;-webkit-text-size-adjust:100%;scrollbar-gutter:stable}
body{margin:0;background:var(--bg);color:var(--ink);font:16px/1.75 system-ui,-apple-system,BlinkMacSystemFont,"Segoe UI","PingFang SC","Microsoft YaHei UI","Noto Sans CJK SC",sans-serif;-webkit-font-smoothing:antialiased}
body:has(dialog[open]),body.nav-open{overflow:hidden}
h1,h2,h3,h4,h5,h6,p{margin:0}
a{color:var(--accent);text-decoration:none}
button,input{color:inherit;font:inherit}
button{cursor:pointer;background:none;border:none;padding:0}
a,button{-webkit-tap-highlight-color:transparent}
button,a,summary{touch-action:manipulation}
:focus-visible{outline:3px solid var(--accent);outline-offset:3px;border-radius:4px}
[tabindex="-1"]:focus{outline:none}
button:disabled{cursor:default}
[hidden]{display:none!important}
.i{width:18px;height:18px;flex:none;vertical-align:middle}
.i-external{width:.92em;height:.92em;vertical-align:-.08em;margin:0 .06em}
.sr,.skip:not(:focus){position:absolute;width:1px;height:1px;overflow:hidden;clip-path:inset(50%);white-space:nowrap}
.skip:focus{position:fixed;z-index:100;top:10px;left:10px;background:var(--bg);padding:4px 16px}
#top{border-bottom:1px solid var(--line);background:var(--bg);position:sticky;z-index:6;top:0}
.mast,.layout{width:100%;max-width:var(--frame);margin:auto;padding-inline:var(--gutter)}
.mast{display:flex;align-items:center;gap:22px;min-height:calc(var(--head) - 1px)}
.wordmark{display:inline-flex;align-items:center;gap:9px;line-height:1;color:var(--ink);font-weight:760;font-size:20px;letter-spacing:-.7px;margin-right:auto}
.brand{height:35px;width:35px;flex:none}
.wordmark b{font:600 11.5px/1.65 var(--mono);padding:1px 7px;letter-spacing:0;background:var(--mint);border-radius:6px;color:var(--accent);white-space:nowrap}
.tools,.langs,.iconbtn,#finder,.copy,.inputrow,.compact-toc summary,.bar,.up,.pager span{display:flex;align-items:center}
.tools{gap:14px}
.langs{font-weight:650;font-size:13px;padding:3px;border-radius:10px;background:var(--subtle)}
.langs button{display:grid;place-items:center;white-space:nowrap;height:30px;min-width:42px;line-height:1.2;padding:0 11px;color:var(--muted);border-radius:7px}
.langs button[aria-pressed=true]{background:var(--bg);color:var(--accent);box-shadow:0 1px 4px #002d2b1e}
.iconbtn{justify-content:center;width:36px;height:36px;border-radius:9px;color:var(--muted)}
.iconbtn:hover{color:var(--accent);background:var(--mint)}
.iconbtn .i{width:20px;height:20px}
#hamburger,.dark .i-moon,html:not(.dark) .i-sun{display:none}
#finder{font-size:14px;background:var(--surface);width:min(330px,31vw);padding:0 10px 0 13px;border:1px solid var(--line);height:38px;gap:10px;color:var(--soft);border-radius:10px}
#finder:hover{color:var(--accent);border-color:var(--accent)}
#finder kbd{margin-left:auto;white-space:nowrap;font:12px/1.65 var(--mono);border:1px solid var(--line);padding-inline:6px;border-radius:5px;background:var(--bg)}
.layout{display:grid;grid-template-columns:var(--rail) minmax(0,1fr);column-gap:var(--gutter);align-items:start}
#sidebar,.toc{position:sticky;top:var(--head);max-height:calc(100dvh - var(--head));overflow-y:auto;scrollbar-width:thin;scrollbar-color:var(--line) transparent;overscroll-behavior:contain}
#sidebar{height:calc(100vh - var(--head));padding:36px 18px 22px 0;border-right:1px solid var(--line);display:flex;flex-direction:column}
.navrail{margin-bottom:38px}
.kicker,.eyebrow,.crumb{font-size:12px;letter-spacing:.085em;text-transform:uppercase;font-weight:680;color:var(--soft)}
.kicker{display:block;line-height:1.4;margin:0 0 16px}
#sidebar .kicker{padding:0 11px}
#sidebar nav+nav{margin-top:32px}
.js #sidebar nav+nav{margin-top:0}
#sidebar nav a{display:flex;align-items:flex-start;gap:11px;line-height:1.5;color:var(--muted);font-size:14px;padding:9px 11px;border-radius:8px;font-weight:520;margin-bottom:3px;overflow-wrap:anywhere}
#sidebar nav a .i{margin-top:2px;width:17px;height:17px}
#sidebar nav a:hover{background:var(--surface);color:var(--ink)}
#sidebar nav a[aria-current]{color:var(--accent);background:var(--mint);font-weight:680}
.imprint{border-top:1px solid var(--line);margin-top:auto;display:flex;color:var(--soft);align-items:center;gap:12px;padding:20px 11px 0;font-size:12px;line-height:1.55}
.imprint .i{color:var(--accent)}
.imprint strong{font:500 12px/1.55 var(--mono)}
main,.article-inner,.prose{min-width:0}
article{display:grid;grid-template-columns:minmax(0,1fr) var(--toc);gap:var(--gutter);align-items:start;overflow-wrap:anywhere}
.article-inner{padding:42px 0 62px}
.toc{padding:38px 3px 24px 0}
.toc nav a,.compact-toc a{display:block;line-height:1.55;padding:5px 10px 5px 14px;font-size:13px;color:var(--muted);border-left:2px solid var(--line)}
.toc nav a.level3,.compact-toc a.level3{padding-left:26px;font-size:12.6px}
.toc nav a.level4,.compact-toc a.level4{padding-left:38px}
.toc nav a:hover,.compact-toc a:hover,.toc nav a[aria-current]{color:var(--accent)}
.toc nav a[aria-current]{border-color:var(--accent);font-weight:650}
.toc .up{margin:21px 0 0;padding:14px 0;gap:6px;font-size:13px;color:var(--muted)}
.up:hover,.crumb a:hover{color:var(--accent)}
.compact-toc{display:none}
.crumb{display:flex;align-items:center;gap:12px;letter-spacing:.06em;margin-bottom:12px;font-family:var(--mono)}
.crumb a{color:var(--muted)}
.crumb span:first-of-type{opacity:.65}
h1,h2,h3,h4,h5,h6{text-wrap:balance;line-height:1.3;font-weight:720}
h1{font-size:clamp(32px,3vw,46px);letter-spacing:-.035em}
h1:lang(zh-CN){letter-spacing:-.01em}
.hero{position:relative;isolation:isolate;overflow:hidden;min-height:184px;display:flex;align-items:center;border:1px solid var(--line);border-radius:17px;background:linear-gradient(105deg,var(--surface),var(--mint));margin-bottom:27px}
.hero-inner{width:72%;padding:32px 0 32px 30px}
.hero h1{font-size:clamp(30px,2.9vw,44px)}
.land{width:40%;position:absolute;right:-4%;top:50%;transform:translateY(-50%);z-index:-1;mask-image:linear-gradient(to right,transparent 3%,#000 23%)}
.eyebrow{font:650 12px/1.5 var(--mono);color:var(--accent);letter-spacing:.045em;margin-bottom:15px}
.prose{margin-top:18px}
.prose>:first-child{margin-top:0}
.prose :is(h2,h3,h4,h5,h6){position:relative;letter-spacing:-.02em;line-height:1.45;margin:30px 0 12px}
.prose h2{font-size:clamp(23px,1.95vw,29px);margin-top:42px;padding-top:26px;border-top:1px solid var(--line)}
.prose h2:first-child{border-top:0;padding-top:0}
.prose h3{font-size:21px}
.prose h4{font-size:18px}
.prose h5,.prose h6{font-size:16px}
.hash{position:absolute;left:-26px;width:26px;opacity:0;text-align:center;transition:opacity .15s}
.hash .i{width:16px;height:16px}
.prose :is(h2,h3,h4,h5,h6):hover .hash,.hash:focus{opacity:1}
.prose p,.prose ol,.prose ul{margin:12px 0}
.prose .lead{font-size:17.5px;line-height:1.8;color:var(--muted)}
.prose:lang(zh-CN){line-height:1.9}
.prose a:not(.hash){text-underline-offset:3px;text-decoration-line:underline;text-decoration-color:var(--edge);text-decoration-thickness:1.3px}
.prose a:hover{text-decoration-color:currentColor}
.prose ol,.prose ul{padding-inline-start:1.52em}
.prose li{margin:.47em 0;padding-inline-start:.23em}
.prose li::marker{color:var(--accent);font-weight:660}
.prose li :is(ol,ul){margin:.3em 0}
.prose strong{font-weight:690}
hr{border:none;border-top:1px solid var(--line);margin:34px 0}
blockquote{margin:20px 0;background:var(--mint);padding:15px 18px;color:var(--ink);font-size:15px;border-radius:0 11px 11px 0;border-left:3px solid var(--accent)}
blockquote.warn{background:var(--warm);border-color:var(--warn)}
.prose blockquote p{margin:0}
code,kbd,pre{font-family:var(--mono)}
code{border-radius:5px;padding:.14em .35em;color:var(--accent);font-size:.91em;background:var(--subtle);white-space:break-spaces;overflow-wrap:anywhere}
.sample,.table-wrap{overflow:hidden;border-radius:12px;margin:18px 0 23px;border:1px solid var(--line)}
.sample{background:#122429;border:1px solid #293d42;color:#e2f4f2}
.bar{justify-content:space-between;border-bottom:1px solid #2e444b;color:#bad2d6;font:500 12px/1.5 var(--mono);padding:4px 7px 4px 18px}
.copy{font:500 13px/1.5 system-ui,sans-serif;gap:6px;border-radius:6px;padding:6px 9px}
.copy:hover,.copy:focus-visible{background:#31484e;color:#fff;outline-color:#72d7c2}
.copy .i{width:15px;height:15px}
.copy.copied{color:#70e8be}
.copy:not(.copied) .i-check,.copy.copied .i-copy{display:none}
pre{font:14px/1.75 var(--mono);overflow:auto;padding:16px 18px;margin:0;tab-size:4}
pre code{font-size:inherit;background:none;color:inherit;white-space:pre;padding:0}
.table-wrap{overflow-x:auto}
table{border-collapse:collapse;width:100%;text-align:left;font-size:14.5px;line-height:1.68}
th,td{padding:11px 15px;vertical-align:top;min-width:94px;overflow-wrap:normal;word-break:normal}
th:first-child,td:first-child{min-width:120px}
td code{white-space:normal;overflow-wrap:anywhere}
td:first-child code{white-space:pre-wrap}
td{border-top:1px solid var(--line)}
th{font-size:13px;background:var(--surface);font-weight:660;color:var(--muted)}
tr:hover td{background:var(--surface)}
.mid{text-align:center}
.num{text-align:right;font-variant-numeric:tabular-nums}
.pager{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:14px;margin-top:48px;padding-top:24px;border-top:1px solid var(--line)}
.pager a{border:1px solid var(--line);border-radius:12px;padding:15px 19px;color:var(--ink);font-size:15px;font-weight:630}
.pager span{gap:7px;font-size:12.5px;color:var(--muted);font-weight:490;margin-bottom:4px}
.pager .next{grid-column:2;text-align:right}
.next span{flex-direction:row-reverse}
.pager a:hover{border-color:var(--edge);color:var(--accent);background:var(--mint)}
dialog{width:min(650px,94%);max-width:none;max-height:85dvh;border:none;border-radius:17px;padding:0;background:var(--bg);color:var(--ink);margin:9vh auto auto;box-shadow:0 25px 100px #00181d48}
dialog::backdrop,#shade{background:#071c2390;backdrop-filter:blur(4px)}
.inputrow{padding:13px 17px;border-bottom:1px solid var(--line);gap:12px}
.inputrow>.i{color:var(--accent);width:22px;height:22px}
.inputrow input{min-width:0;width:100%;padding:5px 0;font-size:17px;border:none;outline:none;background:none}
#count,#hint{font-size:13px;color:var(--muted);padding:11px 21px}
#hint{border-top:1px solid var(--line);font-size:12.5px}
#results{padding:3px 10px;max-height:51vh;overflow:auto;scrollbar-width:thin}
#results a{display:block;border-radius:9px;padding:10px 12px;color:var(--ink);overflow-wrap:anywhere}
#results a[aria-selected=true]{background:var(--mint);box-shadow:inset 3px 0 var(--accent)}
#results strong{font-size:15px}
#results small{display:block;font-size:13px;color:var(--muted);max-height:3.55em;overflow:hidden}
mark{background:var(--mark);color:var(--ink);border-radius:2px}
html:not(.js) .tool,html:not(.js) dialog{display:none!important}
@media(min-width:1081px) and (max-width:1270px){:root{--gutter:30px;--rail:202px;--toc:163px}.hero h1{font-size:30px}.hero-inner{padding-left:23px}.hero{min-height:161px}}
@media(max-width:1080px){
:root{--rail:212px}
article{display:block}.toc{display:none}
.compact-toc{display:block;border:1px solid var(--line);border-radius:10px;padding:6px 14px;margin:18px 0}
.compact-toc summary{cursor:pointer;padding:4px 0;color:var(--muted);gap:8px;font-size:14px;list-style:none}
.compact-toc summary::-webkit-details-marker{display:none}
.compact-toc summary:after{content:"+";margin-left:auto;font-size:19px}
.compact-toc[open] summary:after{content:"−"}
.compact-toc nav{padding:6px 0 10px}
}
@media(max-width:820px){
:root{--head:60px;--gutter:23px}
.mast{gap:13px}.wordmark{font-size:18px}.brand{width:29px;height:29px}
.layout{display:block}
.js #hamburger{display:flex;margin-left:-6px}
.js #sidebar{display:none}
body.nav-open #sidebar{display:flex;position:fixed;z-index:5;left:0;bottom:0;height:calc(100dvh - var(--head));width:min(335px,87vw);background:var(--bg);padding:25px 19px}
#shade{position:fixed;inset:var(--head) 0 0;z-index:4}
.article-inner{padding:28px 0 44px}
#finder{width:36px;height:36px;background:none;border:none;justify-content:center;padding:0}
#finder .i{width:20px;height:20px}
#finder :is(span,kbd){display:none}
.tools{gap:9px}
}
@media(max-width:520px){
:root{--gutter:17px}
html{scrollbar-gutter:auto}
.mast{gap:5px}
.wordmark{font-size:17px;gap:5px}.wordmark b{display:none}.brand{width:26px;height:26px}
.tools{gap:4px}.tools .langs button{font-size:12px;min-width:33px;padding:0 6px}
#theme{margin-right:-5px}
.article-inner{padding-top:21px}
h1,.hero h1{font-size:29px}
.hero{min-height:140px}.hero-inner{width:80%;padding:20px}
.eyebrow{font-size:11px;margin-bottom:11px}
.land{opacity:.65;right:-11%;width:45%;mask-image:linear-gradient(to right,transparent,#000 60%)}
.prose .lead{font-size:16.5px}.prose h2{margin-top:32px;font-size:22px}
.prose h3{font-size:19px}
.hash{left:-16px;width:16px}.hash .i{width:12px}
.pager{gap:8px}.pager a{padding:10px 12px;font-size:14px}
th,td{padding:9px 11px}
#hint{font-size:11px}
}
@media(max-width:365px){.brand{display:none}.wordmark{font-size:15px}.mast{gap:2px}.mast .iconbtn,#finder{width:32px}}
@media print{
:root,.dark{--ink:black;--bg:white;--accent:#064e41}
#top,#sidebar,.toc,.pager,.compact-toc,.hash,.copy,.land,dialog{display:none!important}
article,.layout{display:block}.layout{padding:0}
.sample,pre,pre code,.table-wrap{overflow:visible;white-space:pre-wrap;color:black;background:white}
h1,h2,h3{break-after:avoid}
tr,.sample,.hero{break-inside:avoid}
}
"""


THEME=r"""(()=>{const root=document.documentElement;let value;
try{value=localStorage.getItem("pulseguard-docs-theme")}catch{}
root.classList.add("js");if(value==='dark'||(!value&&window.matchMedia?.('(prefers-color-scheme: dark)').matches))root.classList.add('dark')})();"""
JS=r"""
(()=>{
'use strict';
const id=s=>document.getElementById(s), all=(q,r=document)=>Array.from(r.querySelectorAll(q));
const root=document.documentElement,main=id('main'),sidebar=id('sidebar'),dialog=id('dialog'),query=id('query'),results=id('results');
const texts={
'zh-CN':{search:'搜索文档',placeholder:'搜索功能、命令或参数…',lang:'文档语言',dark:'使用深色主题',light:'使用浅色主题',menu:'导航菜单',skip:'跳到正文',
close:'关闭',results:'搜索结果',hint:'↑ ↓ 选择　Enter 打开　Esc 关闭',start:'浏览全部页面',none:'找不到相符内容，试试更短的关键词。',count:n=>'匹配 '+n+' 个章节',
copied:'已复制',copy:'复制',manual:'已选中，请手动复制',label:'链接到'},
'en':{search:'Search docs',placeholder:'Search features, commands or settings…',lang:'Language',dark:'Use dark theme',light:'Use light theme',menu:'Navigation menu',skip:'Skip to content',
close:'Close',results:'Search results',hint:'↑ ↓ Navigate　 Enter Open　 Esc Close',start:'Browse pages',none:'No matches. Try a shorter keyword.',count:n=>n+' matching section'+(n===1?'':'s'),
copied:'Copied',copy:'Copy',manual:'Selected, copy manually',label:'Link to'}
};
let lang='zh-CN',tr=texts[lang],current,sections=[],sectionLinks=[],activeSection='',pinned=null,raf=0,choice=-1;
const pages=new Map(all('article').map(a=>[a.dataset.page,a])),index={};
function pref(k,v){try{if(v!==undefined)localStorage.setItem('pulseguard-docs-'+k,v);else return localStorage.getItem('pulseguard-docs-'+k)}catch{}}
function attr(el,key,val){el.setAttribute(key,val)}
function title(el,label){attr(el,'aria-label',label);el.title=label}
function themeLabel(){title(id('theme'),root.classList.contains('dark')?tr.light:tr.dark)}
id('theme').onclick=()=>{const dark=root.classList.toggle('dark');pref('theme',dark?'dark':'light');themeLabel()};
function localise(code){
    lang=code;tr=texts[lang];root.lang=lang;
    id('brand').href='#'+lang+'/home';
    id('skip').textContent=tr.skip;
    title(id('finder'),tr.search);title(id('hamburger'),tr.menu);
    id('finder').querySelector('span').textContent=tr.search;
    attr(id('langs'),'aria-label',tr.lang);
    for(const b of all('[data-lang]'))attr(b,'aria-pressed',String(b.dataset.lang===lang));
    for(const n of all('nav[lang]',sidebar))n.hidden=n.lang!==lang;
    attr(dialog,'aria-label',tr.search);attr(query,'aria-label',tr.search);query.placeholder=tr.placeholder;
    attr(results,'aria-label',tr.results);title(id('cancel'),tr.close);id('hint').textContent=tr.hint;
    themeLabel();
}
function menu(open,where=false){
    document.body.classList.toggle('nav-open',open);
    attr(id('hamburger'),'aria-expanded',String(open));id('shade').hidden=!open;
    main.inert=open;
    if(open)sidebar.querySelector('a[aria-current]')?.focus();
    else if(where)id('hamburger').focus();
}
id('hamburger').onclick=()=>menu(id('shade').hidden);
id('shade').onclick=()=>menu(false,true);
window.addEventListener('resize',()=>{if(innerWidth>820)menu(false)});
id('skip').onclick=e=>{e.preventDefault();menu(false);main.focus()};
function topMargin(){return id('top').getBoundingClientRect().height+38}
function track(){
    raf=0;
    const edge=topMargin();let picked='';
    for(const h of sections){if(h.getBoundingClientRect().top<=edge)picked=h.id;else break}
    // Browsers clamp normal scroll position at the last screen. Keep an
    // explicitly selected heading pinned until the user scrolls again.
    if(pinned&&Math.abs(window.scrollY-pinned.y)>1)pinned=null;
    if(pinned)picked=pinned.key;
    activeSection=picked;
    for(const link of sectionLinks){
        if(picked&&link.hash==='#'+picked)attr(link,'aria-current','location');
        else link.removeAttribute('aria-current');
    }
}
window.addEventListener('scroll',()=>{if(!raf)raf=requestAnimationFrame(track)},{passive:true});
function navigate(){
    menu(false);
    let hash=location.hash.slice(1);
    try{hash=decodeURIComponent(hash)}catch{hash=''}
    const parts=hash.split('/');
    const code=Object.hasOwn(texts,parts[0])?parts[0]:pref('lang')==='en'?'en':'zh-CN';
    let route=code+'/'+(parts[1]||'home');
    if(!pages.has(route))route=code+'/home';
    localise(code);
    current=pages.get(route);
    for(const a of pages.values())a.hidden=a!==current;
    document.title=current.dataset.name+' · PulseGuard Wiki';
    for(const a of all('.navrail a')){
        if(a.hash==='#'+route)attr(a,'aria-current','page');
        else a.removeAttribute('aria-current');
    }
    const selected=sidebar.querySelector('a[aria-current]');
    if(selected){
        const rect=selected.getBoundingClientRect(),box=sidebar.getBoundingClientRect();
        if(rect.bottom>box.bottom-20||rect.top<box.top+20)sidebar.scrollTop+=rect.top-box.top-40;
    }
    sections=all('.prose :is(h2,h3,h4,h5,h6)',current);
    sectionLinks=all('.toc nav a,.compact-toc nav a',current);
    const target=sections.find(h=>h.id===route+'/'+parts[2]);
    for(const det of all('details[open]'))det.open=false;
    pinned=null;
    if(target){target.focus({preventScroll:true});target.scrollIntoView({block:'start'});pinned={key:target.id,y:window.scrollY}}
    else {window.scrollTo(0,0);if(location.hash)current.querySelector('h1').focus({preventScroll:true})}
    track();
}
function go(route){
    if(location.hash==='#'+route)navigate();
    else location.hash='#'+route;
}
for(const b of all('[data-lang]'))b.onclick=()=>{
    if(lang===b.dataset.lang)return;
    const route=b.dataset.lang+'/'+current.dataset.page.split('/')[1];
    const section=(activeSection||'').split('/')[2];
    pref('lang',b.dataset.lang);
    go(route+(section&&id(route+'/'+section)?'/'+section:''));
};
window.addEventListener('hashchange',navigate);
document.addEventListener('click',e=>{
    const a=e.target.closest('a[href^="#"]');
    if(!a||a.id==='skip'||e.metaKey||e.ctrlKey||e.shiftKey||e.altKey||e.defaultPrevented)return;
    e.preventDefault();
    if(dialog.open)dialog.close();
    go(a.hash.slice(1));
});
function clean(s){return s.replace(/\s+/g,' ').trim()}
function makeIndex(code){
    const rows=[];
    for(const page of pages.values()){
        if(page.lang!==code)continue;
        const name=page.dataset.name;
        let row={name,title:'',link:page.id,text:''};
        rows.push(row);
        for(const el of page.querySelector('.prose').children){
            if(/^H[2-6]$/.test(el.tagName)){
                row={name,title:clean(el.textContent),link:el.id,text:''};
                rows.push(row);continue;
            }
            const items=all('pre,li,th,td',el);
            row.text+=clean(items.length?items.map(item=>item.textContent).join(' '):el.textContent)+' ';
        }
    }
    for(const row of rows){
        row.heading=(row.title?row.name+'  /  '+row.title:row.name);
        row.h=row.heading.toLowerCase();row.t=row.text.toLowerCase();
    }
    return rows;
}
function relevant(row,terms){
    let score=0;
    for(const term of terms){
        const at=row.t.indexOf(term),head=row.h.includes(term);
        if(!head&&at<0)return -1;
        score+=(head?9:0)+(at>=0?2:0)+(row.name.toLowerCase()===term?6:0);
    }
    return score;
}
function highlight(el,s,terms){
    const low=s.toLowerCase();let pos=0;
    while(pos<s.length){
        let next=-1,size=0;
        for(const term of terms){
            const found=low.indexOf(term,pos);
            if(found>=0&&(next<0||found<next)){next=found;size=term.length}
        }
        if(next<0)break;
        el.append(s.slice(pos,next));
        const mk=document.createElement('mark');mk.textContent=s.slice(next,next+size);el.append(mk);
        pos=next+size;
    }
    el.append(s.slice(pos));
}
function select(n,scroll=true){
    const rows=results.children;
    if(choice>=0&&rows[choice])attr(rows[choice],'aria-selected','false');
    choice=rows.length?(n+rows.length)%rows.length:-1;
    if(choice<0){query.removeAttribute('aria-activedescendant');return}
    const selected=rows[choice];
    attr(query,'aria-activedescendant',selected.id);attr(selected,'aria-selected','true');
    if(scroll)selected.scrollIntoView({block:'nearest'});
}
function search(){
    const terms=Array.from(new Set(clean(query.value.toLowerCase()).split(' ').filter(Boolean)));
    const pool=index[lang]??=makeIndex(lang);
    const matches=terms.length?pool.map(row=>({row,score:relevant(row,terms)})).filter(r=>r.score>=0).sort((a,b)=>b.score-a.score).map(a=>a.row):pool.filter(row=>!row.title);
    results.replaceChildren();
    id('count').textContent=terms.length?(matches.length?tr.count(matches.length):tr.none):tr.start;
    matches.forEach((row,i)=>{
        const a=document.createElement('a');
        a.href='#'+row.link;a.id='result-'+i;a.tabIndex=-1;attr(a,'role','option');attr(a,'aria-selected','false');
        const label=document.createElement('strong');highlight(label,row.heading,terms);a.append(label);
        if(row.text&&terms.length){
            const first=terms.map(t=>row.t.indexOf(t)).filter(x=>x>=0).sort((a,b)=>a-b)[0]??0;
            const start=Math.max(0,first-(lang==='en'?36:20)),end=start+(lang==='en'?148:92);
            const excerpt=document.createElement('small');
            highlight(excerpt,(start?'…':'')+row.text.slice(start,end)+(row.text.length>end?'…':''),terms);
            a.append(excerpt);
        }
        results.append(a);
    });
    results.scrollTop=0;choice=-1;select(0,false);
}
function show(){
    menu(false);
    if(!dialog.open){query.value='';dialog.showModal();search()}
    query.focus();query.select();
}
id('finder').onclick=show;
id('cancel').onclick=()=>dialog.close();
dialog.addEventListener('click',e=>{
    const rect=dialog.getBoundingClientRect();
    if(e.target===dialog&&(e.clientX<rect.left||e.clientX>rect.right||e.clientY<rect.top||e.clientY>rect.bottom))dialog.close();
});
query.addEventListener('input',search);
results.addEventListener('pointermove',e=>{
    const item=e.target.closest('a');
    if(item)select(Number(item.id.slice(7)),false);
});
document.addEventListener('keydown',e=>{
    if(e.isComposing)return;
    if(dialog.open){
        if(e.key==='Escape'){e.preventDefault();dialog.close();return}
        if(e.key==='ArrowDown'||e.key==='ArrowUp'){e.preventDefault();select(choice+(e.key==='ArrowDown'?1:-1))}
        else if(e.key==='Enter'&&e.target===query&&choice>=0){e.preventDefault();results.children[choice].click()}
        return;
    }
    if(e.key==='Escape'&&!id('shade').hidden){e.preventDefault();menu(false,true);return}
    if((e.key==='/'&&!e.ctrlKey&&!e.metaKey&&!e.altKey)||((e.ctrlKey||e.metaKey)&&e.key.toLowerCase()==='k')){
        if(e.target.matches('input,textarea,[contenteditable]'))return;
        e.preventDefault();show();
    }
});
if(/Mac|iPhone|iPad/.test(navigator.platform||''))id('finder').querySelector('kbd').textContent='⌘ K';
for(const b of all('[data-copy]'))b.onclick=async()=>{
    const code=b.closest('.sample').querySelector('code');
    const brief=texts[b.closest('article').lang];
    let ok=false;
    try{await navigator.clipboard.writeText(code.textContent);ok=true}
    catch{
        const selection=window.getSelection(),range=document.createRange();
        range.selectNodeContents(code);selection.removeAllRanges();selection.addRange(range);
        try{ok=document.execCommand('copy')}catch{}
        if(ok)selection.removeAllRanges();
    }
    const msg=ok?brief.copied:brief.manual;
    id('notice').textContent=msg;b.classList.toggle('copied',ok);b.querySelector('span').textContent=msg;
    clearTimeout(b._timer);b._timer=setTimeout(()=>{b.classList.remove('copied');b.querySelector('span').textContent=brief.copy;id('notice').textContent=''},2300);
};
navigate();
})();
"""
def build(source:Path,target:Path):
    WARNINGS.clear()
    by_lang={code:{p.stem for p in (source/code).glob('*.md')} for code in LANGS}
    keys=by_lang[LANGS[0]]
    if 'home' not in keys:raise ValueError('home.md is required')
    if by_lang[LANGS[1]]!=keys:raise ValueError(f'language files do not match: {keys ^ by_lang[LANGS[1]]}')
    for key in keys:
        if not re.fullmatch(r'[A-Za-z0-9_-]+',key):raise ValueError(f'Use ASCII file names. Invalid key {key!r}')
    order=['home']
    orderfile=source/'order.txt'
    if orderfile.is_file():
        for line in orderfile.read_text(encoding='utf-8-sig').splitlines():
            name=line.strip().removesuffix('.md')
            if not name or name.startswith('#'):continue
            if name not in keys:raise ValueError(f'order.txt references missing page {name}')
            if name not in order:order.append(name)
    order+=sorted(keys.difference(order))
    pages={lang+'/'+key:Page.load(source/lang/(key+'.md')) for lang in LANGS for key in order}
    for key in order:
        a,b=(pages[code+'/'+key] for code in LANGS)
        if [i[1] for i in a.labels]!=[i[1] for i in b.labels]:
            WARNINGS.add(f'{key}: section sequence differs between translations')
    html=''.join(ui(pages,order))
    shas=' '.join("'sha256-"+base64.b64encode(hashlib.sha256(s.encode()).digest()).decode()+"'" for s in [THEME,JS])
    result=f'''<!doctype html>
<html lang="zh-CN"><head>
<meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src {shas}; style-src 'unsafe-inline'; img-src data:; base-uri 'none'; form-action 'none'; connect-src 'none'">
<meta name="referrer" content="no-referrer">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>PulseGuard {VERSION} · Wiki</title>
<script>{THEME}</script>
<style>{CSS}</style>
</head><body>{html}<script>{JS}</script></body></html>'''
    target.parent.mkdir(parents=True,exist_ok=True)
    target.write_text(result,encoding='utf-8',newline='\n')
    for warning in sorted(WARNINGS):print('WARNING:',warning,file=sys.stderr)
    print(f'{target}: {len(order)} pages x {len(LANGS)} languages, {sum(len(p.labels) for p in pages.values())} section anchors, {len(WARNINGS)} warnings')

if __name__=='__main__':
    parser=argparse.ArgumentParser(description='Build the bilingual PulseGuard wiki')
    parser.add_argument('input',type=Path)
    parser.add_argument('output',type=Path)
    args=parser.parse_args()
    build(args.input,args.output)
