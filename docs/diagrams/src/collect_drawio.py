"""把 docs/diagrams/drawio/ 里的绘图源文件按报告图号整理到提交目录。
图号从报告源文件（shared.json + 何梓强.json）里按章、按出现顺序计算，与 Word 报告一致。
用法：python3 docs/diagrams/src/collect_drawio.py <输出目录>
"""
import json, os, shutil, sys

DOCS = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
CHAPTER_DIR = {2: '第2章-需求分析', 3: '第3章-数据库设计', 4: '第4章-系统设计', 5: '第5章-何梓强模块设计'}

def figures():
    sh = json.load(open(f'{DOCS}/report/shared.json'))
    me = json.load(open(f'{DOCS}/report/何梓强.json'))
    for ch in sh['chapters'] + me['chapters']:
        n = 0
        for b in ch['blocks']:
            if b.get('t') == 'img':
                n += 1
                yield ch['no'], f"图{ch['no']}-{n}", b['caption'], b['path']

def main(out):
    rows = []
    for no, label, caption, path in figures():
        stem = os.path.splitext(os.path.basename(path))[0]
        src = f'{DOCS}/diagrams/drawio/{stem}.drawio'
        if not path.startswith('diagrams/') or not os.path.exists(src):
            continue  # 界面截图不是 draw.io 绘制的
        d = os.path.join(out, CHAPTER_DIR[no]); os.makedirs(d, exist_ok=True)
        name = f'{label}-{caption}'
        shutil.copy2(src, f'{d}/{name}.drawio')
        shutil.copy2(f'{DOCS}/{path}', f'{d}/{name}.png')
        rows.append((label, caption, f'{CHAPTER_DIR[no]}/{name}.drawio', f'docs/diagrams/drawio/{stem}.drawio', f'docs/{path}'))
    with open(os.path.join(out, '图号对照表.md'), 'w') as f:
        f.write('# draw.io 绘图源文件（按报告图号整理）\n\n')
        f.write(f'共 {len(rows)} 张图，每张图都有 `.drawio` 源文件和报告里实际使用的 `.png`。'
                '`.drawio` 用 draw.io 桌面版或 app.diagrams.net 打开即可编辑。\n\n')
        f.write('| 图号 | 图名 | 本文件夹中的文件 | 项目中的原文件 |\n|---|---|---|---|\n')
        for label, caption, here, src, png in rows:
            f.write(f'| {label} | {caption} | `{here}` | `{src}` |\n')
        f.write('\n## 修改图之后怎么更新报告\n\n'
                '这里是提交用的副本，报告引用的是项目里的原文件（上表最后一列）。改图时：\n\n'
                '1. 用 draw.io 打开项目里的原文件修改并保存；\n'
                '2. 「文件 → 导出为 → PNG」，缩放选 200%，覆盖 `rail-drill/docs/` 下同名的 PNG'
                '（第 2、4、5 章的图同时覆盖 `docs/diagrams/drawio/` 里的同名 PNG）；\n'
                '3. 在 `rail-drill/docs` 下运行 `bash report/tools/make_docx.sh` 重新生成报告；\n'
                '4. 运行 `python3 diagrams/src/collect_drawio.py <本文件夹>` 刷新这里的副本。\n\n'
                '第 3 章的 7 张实体属性图（图3-2～图3-8）由 `docs/diagrams/src/er_attributes.py` 生成，'
                '改属性时优先改脚本再重新生成，手工改 `.drawio` 会在下次运行脚本时被覆盖。\n')
    print(f'{len(rows)} figures ->', out)

if __name__ == '__main__':
    main(sys.argv[1])
