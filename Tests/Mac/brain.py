"""A stand-in for the model on a Mac."""
import base64, json, re, sys, os
from http.server import BaseHTTPRequestHandler, HTTPServer
out = sys.argv[1]; os.makedirs(out, exist_ok=True); turn = 0; log = open(out + '/brain.log', 'w', buffering=1)
class Brain(BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def do_POST(self):
        global turn
        body = json.loads(self.rfile.read(int(self.headers['Content-Length']))); turn += 1
        parts = body['messages'][-1]['content']; text = parts[0]['text']
        if len(parts) > 1: open(f'{out}/seen{turn}.jpg', 'wb').write(base64.b64decode(parts[1]['image_url']['url'].split(',')[1]))
        items = re.findall(r'\[(\d+)\] ([\w ]+?) "(.*)" at', text)
        asked = [c['id'] for m in body['messages'] for c in (m.get('tool_calls') or [])]; answered = [m['tool_call_id'] for m in body['messages'] if m['role'] == 'tool']
        print(f"--- turn {turn} image={len(parts) > 1} controls={len(items)} paired={asked == answered} last={[m['content'][:120] for m in body['messages'] if m['role'] == 'tool'][-2:]}\n{text[:900]}", file=log)
        def s(tool, **a): return {'id': f'c{turn}{tool}', 'type': 'function', 'function': {'name': tool, 'arguments': json.dumps(a)}}
        find = lambda w: next((int(i[0]) for i in items if w.lower() in i[2].lower()), None)
        calls = {1: [s('open_app', name='TextEdit')], 2: [s('press_keys', keys='cmd+n')], 3: [s('type_text', text='مرحبا من Ibra Dive\nHello')],
                 4: [s('press_keys', keys='cmd+a'), s('menu', path='Edit > Copy')], 5: [s('open_app', name='الحاسبة')],
                 6: [s('click', target='7', id=find('7') or 0)] if find('7') else [s('press_keys', keys='7')], 7: [s('confirm', question='تريد أمسح الملاحظة نهائياً؟')]}.get(turn, [s('reply', text='كملت كل الخطوات')])
        reply = json.dumps({'choices': [{'message': {'role': 'assistant', 'content': None, 'tool_calls': calls}}]}).encode()
        self.send_response(200); self.send_header('Content-Length', str(len(reply))); self.end_headers(); self.wfile.write(reply)
HTTPServer(('127.0.0.1', 8099), Brain).serve_forever()
