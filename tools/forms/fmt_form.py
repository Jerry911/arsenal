# Writes a bundled form JSON with one field / one mapping entry per line.
import json, sys
def dump(d, path):
    out = ['{']
    keys = list(d.keys())
    for i, k in enumerate(keys):
        comma = ',' if i < len(keys) - 1 else ''
        v = d[k]
        if k == 'addFields':
            out.append(f'  "{k}": [')
            for j, f in enumerate(v):
                out.append('    ' + json.dumps(f, ensure_ascii=False) + (',' if j < len(v) - 1 else ''))
            out.append('  ]' + comma)
        elif k == 'mapping':
            out.append(f'  "{k}": {{')
            items = list(v.items())
            for j, (a, b) in enumerate(items):
                out.append('    ' + json.dumps(a, ensure_ascii=False) + ': ' + json.dumps(b, ensure_ascii=False) + (',' if j < len(items) - 1 else ''))
            out.append('  }' + comma)
        else:
            out.append(f'  "{k}": ' + json.dumps(v, ensure_ascii=False) + comma)
    out.append('}')
    open(path, 'w').write('\n'.join(out) + '\n')
if __name__ == '__main__':
    for p in sys.argv[1:]:
        dump(json.load(open(p)), p)
