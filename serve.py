"""Serve the iPhone edition on one private interface. Never expose files or log the access path."""
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import ipaddress, secrets, subprocess, sys, re
from urllib.parse import urlsplit
import json

def address():
    if '--test' in sys.argv:
        return '127.0.0.1'
    for device in ('en0','en1','en2'):
        found=subprocess.run(['ipconfig','getifaddr',device],capture_output=True,text=True).stdout.strip()
        if found and any(ipaddress.ip_address(found) in ipaddress.ip_network(n) for n in ['10.0.0.0/8','172.16.0.0/12','192.168.0.0/16']):
            return found
    sys.exit('请连接家庭 Wi-Fi 后重试。')

prefix='/'+secrets.token_urlsafe(24)+'/'
page=Path(__file__).with_name('index.html').read_bytes()
class Handler(BaseHTTPRequestHandler):
    def log_message(self,*args): pass
    def do_GET(self):
        if self.headers.get('Host')!=host or not self.path.startswith(prefix):
            return self.send_error(404)
        path=self.path[len(prefix):]
        data=page
        if path:
            if re.fullmatch('api/index/[14]',path):
                query='season/index/result?season_type='+path[-1]+'&order=0&sort=0&page=1&pagesize=100&type=1'
            elif re.fullmatch('api/episodes/[1-9][0-9]{0,9}',path):
                query='view/web/season?season_id='+path.split('/')[-1]
            else:
                return self.send_error(404)
            try:
                data=subprocess.check_output(['curl','-q','-fsS','--max-time','15','--max-filesize','12000000','-A','Aster/0.4.0 iOS','https://api.bilibili.com/pgc/'+query])
                json.loads(data)
            except (ValueError,subprocess.SubprocessError):
                return self.send_error(502)
        self.send_response(200)
        self.send_header('Content-Type',('application/json' if path else 'text/html')+'; charset=utf-8')
        self.send_header('Cache-Control','no-store')
        self.send_header('Content-Length',str(len(data)))
        self.send_header('Referrer-Policy','strict-origin-when-cross-origin')
        self.send_header('X-Frame-Options','DENY')
        self.end_headers()
        self.wfile.write(data)
server=ThreadingHTTPServer((address(),0 if '--test' in sys.argv else 18736),Handler)
host='%s:%d'%server.server_address
print('用同一 Wi-Fi 的 iPhone 打开 http://'+host+prefix,flush=True)
print('仅在可信网络使用。保持窗口开启。按 Control+C 停止。')
try: server.serve_forever()
except KeyboardInterrupt: server.server_close()
