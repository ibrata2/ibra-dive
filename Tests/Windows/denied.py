"""A service that refuses the key, the way Google does."""
import json, sys
from http.server import BaseHTTPRequestHandler, HTTPServer
class No(BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def do_POST(self):
        self.rfile.read(int(self.headers['Content-Length'])); open(sys.argv[1] + '/denied.log', 'a').write(self.headers.get('Authorization', '') + '\n')
        reply = json.dumps([{'error': {'code': 403, 'message': 'Your project has been denied access. Please contact support.', 'status': 'PERMISSION_DENIED'}}]).encode()
        self.send_response(403); self.send_header('Content-Length', str(len(reply))); self.end_headers(); self.wfile.write(reply)
HTTPServer(('127.0.0.1', 8098), No).serve_forever()
