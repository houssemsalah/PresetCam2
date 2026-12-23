"""Summarise an Android method trace (dmtrace v3, non-streaming): inclusive wall ms per method on one thread."""
import struct, sys, collections
data = open(sys.argv[1], 'rb').read()
thread_want = sys.argv[2] if len(sys.argv) > 2 else 'main'
top = int(sys.argv[3]) if len(sys.argv) > 3 else 40
i = data.index(b'*end\n') + 5
head = data[:i].decode('utf-8', 'replace').splitlines()
sec = None; threads = {}; methods = {}; opts = {}
for line in head:
    if line.startswith('*'):
        sec = line[1:]; continue
    if sec == 'version' and '=' in line:
        k, v = line.split('=', 1); opts[k] = v
    elif sec == 'threads':
        t, n = line.split('\t', 1); threads[int(t)] = n
    elif sec == 'methods':
        p = line.split('\t'); methods[int(p[0], 16)] = p[1] + '.' + p[2]
b = data[i:]
magic, ver, hoff, start = struct.unpack_from('<IHHQ', b, 0)
rsize = struct.unpack_from('<H', b, 16)[0] if ver >= 3 else 10
dual = opts.get('clock') == 'dual'
tids = [t for t, n in threads.items() if n == thread_want]
stacks = collections.defaultdict(list); incl = collections.Counter(); calls = collections.Counter()
pos = hoff; last_wall = 0
while pos + rsize <= len(b):
    tid, mv = struct.unpack_from('<HI', b, pos)
    wall = struct.unpack_from('<I', b, pos + 10)[0] if dual else struct.unpack_from('<I', b, pos + 6)[0]
    pos += rsize
    act = mv & 3; mid = mv & ~3
    st = stacks[tid]
    if act == 0:
        st.append((mid, wall))
    else:
        while st:
            m, w0 = st.pop()
            if tid in tids and not any(x[0] == m for x in st):
                incl[m] += wall - w0; calls[m] += 1
            if m == mid:
                break
    last_wall = max(last_wall, wall)
print('threads:', ', '.join(f'{t}:{n}' for t, n in sorted(threads.items())[:12]), '...', 'span ms', last_wall / 1000)
for m, us in incl.most_common(top):
    print(f'{us/1000:9.1f} ms  {calls[m]:6d}  {methods.get(m, hex(m))}')
# The app's own methods, which are what a fix can change.
mine = [(m, us) for m, us in incl.most_common() if methods.get(m, '').startswith(('com.presetcam', 'androidx.camera'))]
print('app and CameraX methods on', thread_want)
for m, us in mine[:top]:
    print(f'{us/1000:9.1f} ms  {calls[m]:6d}  {methods.get(m, hex(m))}')
