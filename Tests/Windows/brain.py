"""A stand-in for the model on a Windows PC."""
import base64, json, re, sys, os
from http.server import BaseHTTPRequestHandler, HTTPServer
out = sys.argv[1]; os.makedirs(out, exist_ok=True); turn = 0; log = open(out + '/brain.log', 'w', buffering=1, encoding='utf-8')
class Brain(BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def send(self, message):
        reply = json.dumps({'choices': [{'message': message}]}).encode(); self.send_response(200); self.send_header('Content-Type', 'application/json'); self.send_header('Content-Length', str(len(reply))); self.end_headers(); self.wfile.write(reply)
    def do_POST(self):
        global turn
        body = json.loads(self.rfile.read(int(self.headers['Content-Length'])))
        parts = body['messages'][-1]['content']; sound = [p for p in parts if p['type'] == 'input_audio']
        if sound:
            wav = base64.b64decode(sound[0]['input_audio']['data']); open(f'{out}/heard.wav', 'wb').write(wav); print(f'heard {len(wav)} bytes, {wav[:4]}', file=log)
            return self.send({'role': 'assistant', 'content': 'اكتبلي ملاحظة وبعدها جرب الحاسبة'})
        turn += 1; text = parts[0]['text']
        if len(parts) > 1: open(f'{out}/seen{turn}.jpg', 'wb').write(base64.b64decode(parts[1]['image_url']['url'].split(',')[1]))
        items = re.findall(r'\[(\d+)\] (\w+) "(.*)" at', text)
        asked = [c['id'] for m in body['messages'] for c in (m.get('tool_calls') or [])]; answered = [m['tool_call_id'] for m in body['messages'] if m['role'] == 'tool']
        kept = all(m.get('extra') == 'keep' for m in body['messages'] if m.get('tool_calls'))
        print(f"--- turn {turn} image={len(parts) > 1} controls={len(items)} paired={asked == answered} kept={kept} last={[m['content'][:160] for m in body['messages'] if m['role'] == 'tool'][-2:]}\n{text[:1300]}", file=log)
        def s(tool, **a): return {'id': f'c{turn}{tool}', 'type': 'function', 'function': {'name': tool, 'arguments': json.dumps(a)}}
        find = lambda w, k='': next((int(i[0]) for i in items if re.fullmatch(w, i[2], re.I) and k in i[1]), None)
        has = lambda w: w in text
        def click(w, k=''): return s('click', target=w, id=find(w, k) or 0)
        steps = {1: lambda: [s('open_app', name='المفكرة')], 2: lambda: [s('type_text', text='مرحبا من Ibra Dive\nHello 123')],
                 3: lambda: [print('NOTEPAD', 'ok' if has('مرحبا من Ibra Dive Hello 123') else 'WRONG', file=log), s('press_keys', keys='ctrl+a'), s('press_keys', keys='ctrl+c'), s('press_keys', keys='end')][1:],
                 4: lambda: [click('File', 'menu')], 5: lambda: [print('MENU', 'ok' if re.search(r'"(Save As|Open|Page Setup|Exit)', text) else 'WRONG', file=log), s('press_keys', keys='esc', times=2)][1:],
                 6: lambda: [s('open_app', name='الحاسبة')], 7: lambda: [click('7|Seven', 'button')], 8: lambda: [s('press_keys', keys='plus'), s('press_keys', keys='5'), s('press_keys', keys='enter')],
                 9: lambda: [print('CALC', 'ok' if re.search(r'"[^"]*\b12\b', text) else 'WRONG', file=log), s('open_folder', path='Documents')][1:],
                 10: lambda: [print('FOLDER', 'ok' if 'explorer' in text.lower() and 'Documents' in text else 'WRONG', file=log), s('open_url', url='http://127.0.0.1:8099/page')][1:],
                 11: lambda: [s('wait', seconds=5), s('wait', seconds=3)], 12: lambda: [click('search box|.*search box.*', 'field'), s('type_text', text='سعر الدولار', submit=True)],
                 13: lambda: [print('WEB', 'ok' if has('sent سعر الدولار') else 'WRONG', file=log), s('confirm', question='تريد أمسح الملاحظة نهائياً؟')][1:]}
        calls = steps.get(turn, lambda: [s('reply', text='كملت كل الخطوات')])()
        if turn == 14: print('CONFIRM', 'ok' if 'OK, the owner allows it.' in [m['content'] for m in body['messages'] if m['role'] == 'tool'] else 'WRONG', file=log)
        if turn >= 14: print('END paired', asked == answered, 'kept', kept, file=log)
        self.send({'role': 'assistant', 'content': None, 'extra': 'keep', 'tool_calls': calls})
    def do_GET(self):
        page = '''<!doctype html><meta charset=utf-8><title>Test page</title><h1>Test page</h1><input aria-label="search box" onkeydown="if(event.key=='Enter')document.querySelector('h1').textContent='sent '+this.value">'''.encode()
        self.send_response(200); self.send_header('Content-Type', 'text/html; charset=utf-8'); self.send_header('Content-Length', str(len(page))); self.end_headers(); self.wfile.write(page)
HTTPServer(('127.0.0.1', 8099), Brain).serve_forever()
