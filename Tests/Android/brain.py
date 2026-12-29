"""A stand-in for the model: reads the list of controls like a real one and answers with steps."""
import base64, json, re, sys, os
from http.server import BaseHTTPRequestHandler, HTTPServer
out = sys.argv[1]; os.makedirs(out, exist_ok=True); turn = 0; stage = 0; waits = [0]; log = open(out + '/brain.log', 'w', buffering=1)
def step(tool, **a): return {'id': f'c{turn}{tool}', 'type': 'function', 'function': {'name': tool, 'arguments': json.dumps(a)}}
class Brain(BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def do_POST(self):
        global turn
        body = json.loads(self.rfile.read(int(self.headers['Content-Length']))); turn += 1
        parts = body['messages'][-1]['content']; text = parts[0]['text']; image = len(parts) > 1
        if image: open(f'{out}/seen{turn}.jpg', 'wb').write(base64.b64decode(parts[1]['image_url']['url'].split(',')[1]))
        items = re.findall(r'\[(\d+)\] (\w+) "(.*)" at (\d+),(\d+)', text)
        results = [m['content'] for m in body['messages'] if m['role'] == 'tool']
        # Every step the model asked for must have exactly one answer.
        asked = [c['id'] for m in body['messages'] for c in (m.get('tool_calls') or [])]
        answered = [m['tool_call_id'] for m in body['messages'] if m['role'] == 'tool']
        print(f'--- turn {turn} image={image} controls={len(items)} paired={asked == answered} last={results[-1:]}\n{text[:1500]}', file=log)
        def find(*words): return next((int(i[0]) for w in words for i in items if w.lower() in i[2].lower() and i[1] != 'text'), None)
        global stage
        # A page that is still opening has no names yet. A real model waits as well.
        field = any(i[1] == 'field' for i in items)
        if stage > 0 and stage < 7 and waits[0] < 6 and (not items or stage == 2 and 'TV' not in out and not field): waits[0] += 1; calls = [step('wait', seconds=2)]
        else:
            stage += 1
            if stage == 1: calls = [step('open_settings', page='main')]
            elif stage == 2 and 'Phone' in out: calls = [step('open_url', url='http://10.0.2.2:8099/page')]
            elif stage == 3 and 'Phone' in out: hit = find('search box') or next((int(i[0]) for i in items if i[1] == 'field'), 0); calls = [step('tap', target='search box', id=hit), step('type_text', text='مرحبا wifi', submit=True)]
            elif stage == 2:
                hit = find('Search settings', 'Search')
                calls = [step('tap', target='search', id=hit), step('wait', seconds=3)] if hit else [step('wait', seconds=1)]
            elif stage == 3: calls = [step('type_text', text='مرحبا wifi')]
            elif stage == 4: print('TYPED', 'sent' if 'sent مرحبا wifi' in text else 'ok' if 'مرحبا wifi' in text else 'no field', file=log); calls = [step('open_settings', page='main')]
            elif stage == 5:
                hit = find('Display', 'Sound', 'Network', 'Connected', 'Device Preferences', 'Apps')
                calls = [step('tap', target='a page of Settings', id=hit)] if hit else [step('scroll', direction='down', amount='half')]
            elif stage == 6: calls = [step('scroll', direction='down', amount='half'), step('press', button='back')]
            elif stage == 7: calls = [step('confirm', question='تريد أحذف هذا الملف نهائياً؟')]
            elif stage == 8: calls = [step('press', button='home')]
            else: calls = [step('reply', text='كملت كل الخطوات')]
            print(f'stage {stage}: {[c["function"]["arguments"] for c in calls]}', file=log)
        reply = json.dumps({'choices': [{'message': {'role': 'assistant', 'content': None, 'tool_calls': calls}}]}).encode()
        self.send_response(200); self.send_header('Content-Length', str(len(reply))); self.end_headers(); self.wfile.write(reply)
    def do_GET(self):
        page = '''<!doctype html><meta charset=utf-8><meta name=viewport content="width=device-width"><title>Test page</title><h1>Test page</h1><form onsubmit="document.querySelector('h1').textContent='sent '+document.querySelector('input').value;return false"><input type=search aria-label="search box"></form>'''.encode()
        self.send_response(200); self.send_header('Content-Type', 'text/html; charset=utf-8'); self.send_header('Content-Length', str(len(page))); self.end_headers(); self.wfile.write(page)
HTTPServer(('0.0.0.0', 8099), Brain).serve_forever()
