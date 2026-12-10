"""把 Screen Studio 的多段录制直接拼成一个视频（不经过 Screen Studio 导出）。
画面取原始录制，按 mousemoves/mouseclicks 记录把系统指针画回去（箭头、手形、输入光标，点击处加圆圈），
窗口居中放在 1920×1080 背景上；声音取麦克风原声，去底噪并统一响度。
用法：python3 concat_screenstudio.py <输出.mp4> <项目1.screenstudio> [项目2 ...]
"""
import bisect, json, os, subprocess, sys, tempfile
from PIL import Image, ImageDraw

FPS, OUT_H, BG, SCALE = 30, 1080, '0x1f2937', 2.4   # SCALE：指针相对标准尺寸的放大倍数（录制为 2 倍分辨率，再略放大）
KINDS = ['arrow', 'pointingHand', 'iBeam']           # 其他指针（缩放窗口等）一律按箭头画


def cursor_png(rec, kind, tmp):
    info = {c['id']: c for c in json.load(open(f'{rec}/cursors.json'))}[kind]
    w, h = round(info['standardSize']['width'] * SCALE), round(info['standardSize']['height'] * SCALE)
    out = f'{tmp}/{kind}.png'
    Image.open(f'{rec}/cursors/{kind}.png').convert('RGBA').resize((w, h), Image.LANCZOS).save(out)
    return out, info['hotSpot']['x'] * SCALE, info['hotSpot']['y'] * SCALE


def ring_png(tmp, r=34):
    im = Image.new('RGBA', (2 * r + 8, 2 * r + 8), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.ellipse((4, 4, 2 * r + 4, 2 * r + 4), fill=(64, 158, 255, 70), outline=(64, 158, 255, 220), width=5)
    im.save(f'{tmp}/ring.png'); return f'{tmp}/ring.png', r + 4


def segment(proj, out, tmp):
    rec = f'{proj}/recording'
    md = json.load(open(f'{rec}/metadata.json'))
    disp = next(r for r in md['recorders'] if r['id'].endswith('display'))['sessions'][0]
    t0, dur, b = disp['processTimeStartMs'], disp['durationMs'] / 1000, disp['bounds']
    vw = int(subprocess.run(['ffprobe', '-v', 'error', '-select_streams', 'v:0', '-show_entries', 'stream=width', '-of', 'csv=p=0',
                             f'{rec}/channel-1-display-0.m3u8'], capture_output=True, text=True).stdout.split()[0])
    k = vw / b['width']                                   # 点 → 像素
    ev = sorted(json.load(open(f'{rec}/mousemoves-0.json')) + json.load(open(f'{rec}/mouseclicks-0.json')), key=lambda e: e['processTimeMs'])
    ts = [(e['processTimeMs'] - t0) / 1000 for e in ev]
    downs = [((e['processTimeMs'] - t0) / 1000, e) for e in ev if e['type'] == 'mouseDown']
    curs = {kd: cursor_png(rec, kd, tmp) for kd in KINDS}; ring, rr = ring_png(tmp)
    lines, last = [], {}
    for i in range(int(dur * FPS) + 1):
        t = i / FPS; j = bisect.bisect_right(ts, t) - 1
        st = {}
        if j >= 0:
            e = ev[j]; x, y = (e['x'] - b['x']) * k, (e['y'] - b['y']) * k
            kind = e['cursorId'] if e['cursorId'] in KINDS else 'arrow'
            for kd in KINDS:
                _, hx, hy = curs[kd]; st[kd] = (round(x - hx), round(y - hy)) if kd == kind else (-4000, -4000)
            c = next((d for td, d in reversed(downs) if 0 <= t - td < 0.35), None)
            st['ring'] = (round((c['x'] - b['x']) * k - rr), round((c['y'] - b['y']) * k - rr)) if c else (-4000, -4000)
        else:
            st = {kd: (-4000, -4000) for kd in KINDS + ['ring']}
        cmds = [f'overlay@{n} x {v[0]}, overlay@{n} y {v[1]}' for n, v in st.items() if last.get(n) != v]
        if cmds: lines.append(f'{t:.4f} ' + ', '.join(cmds) + ';')
        last = st
    cmd_file = f'{tmp}/cmd.txt'; open(cmd_file, 'w').write('\n'.join(lines) + '\n')
    names = KINDS + ['ring']; pngs = [curs[n][0] for n in KINDS] + [ring]
    g = [f'[0:v]fps={FPS},sendcmd=f={cmd_file}[m0]']
    for i, n in enumerate(names):
        g.append(f'[{i + 2}:v]format=rgba[p{i}]')
        g.append(f'[m{i}][p{i}]overlay@{n}=x=-4000:y=-4000:shortest=1:eval=frame[m{i + 1}]')
    g.append(f'[m{len(names)}]scale=-2:{OUT_H}:flags=lanczos,pad=1920:{OUT_H}:(ow-iw)/2:0:color={BG},setsar=1,format=yuv420p[v]')
    g.append('[1:a]highpass=f=80,afftdn=nf=-25,loudnorm=I=-16:TP=-1.5:LRA=11,aresample=48000[a]')
    args = ['ffmpeg', '-y', '-loglevel', 'error', '-i', f'{rec}/channel-1-display-0.m3u8', '-i', f'{rec}/channel-2-microphone-0.m4a']
    for p in pngs: args += ['-loop', '1', '-framerate', str(FPS), '-i', p]
    args += ['-filter_complex', ';'.join(g), '-map', '[v]', '-map', '[a]', '-t', f'{dur:.3f}', '-r', str(FPS),
             '-c:v', 'libx264', '-crf', '20', '-preset', 'medium', '-c:a', 'aac', '-b:a', '160k', '-ar', '48000', out]
    r = subprocess.run(args, capture_output=True, text=True)
    if r.returncode: raise SystemExit(f'ffmpeg 失败（{proj}）：{r.stderr[-2000:]}')


if __name__ == '__main__':
    out, projs = sys.argv[1], sys.argv[2:]
    with tempfile.TemporaryDirectory() as tmp:
        parts = []
        for i, p in enumerate(projs, 1):
            seg = f'{tmp}/part{i:02d}.mp4'; segment(p.rstrip('/'), seg, tmp); parts.append(seg); print(f'第 {i} 段完成：{os.path.basename(p)}', flush=True)
        if len(parts) == 1: os.replace(parts[0], out)
        else:
            open(f'{tmp}/list.txt', 'w').write(''.join(f"file '{p}'\n" for p in parts))
            subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', f'{tmp}/list.txt', '-c', 'copy', '-movflags', '+faststart', out], check=True)
    print('已输出', out)
