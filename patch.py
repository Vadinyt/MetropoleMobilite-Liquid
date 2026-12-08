#!/usr/bin/env python3
"""Local-only resource patch for the verified 2025-07-17 split APK set."""
import argparse
import hashlib
import pathlib
import struct
import zipfile

EXPECTED = {
    'base.apk': '6c84da45db06b9929a91f44ed8cfa2c301694dd813649487fe8ee505f22064b0',
    'split_config.arm64_v8a.apk': 'c5bd8129b6b0710d30b627833cd6af6decdb53168fc53e5aa4c5b54f5cb89555',
    'split_config.xxhdpi.apk': '0364d05b3e9e55fe8f62c2003ba6688990cc071ccfa1b9be30eaa579772ce3af',
}
# (offset of Res_value, original type, original value, new type, new value)
PATCHES = {'resources.arsc': [
    (0xd3df8,1,0x7f060105,0x1c,0xffd9dce1), # schedule search stroke
    (0xd3f28,1,0x7f0604a8,0x1c,0xff17191e), # bottom navigation
    (0xd3f38,1,0x7f060371,0x1c,0xffff9258), # selected
    (0xd3f48,1,0x7f0600fe,0x1c,0xffd0d4db), # unselected
    (0xd4a88,1,0x7f06036d,0x1c,0xff17191e), # home gradient end
    (0xd4a98,1,0x7f06036e,0x1c,0xff292d35), # home gradient start
    (0xd5d08,0x1d,0xfffbfcfd,0x1c,0xfff4f5f7), # menu surface
    (0xd6488,0x1d,0xffe94e1b,0x1c,0xff17191e), # header gradient end
    (0xd6498,0x1d,0xffff8330,0x1c,0xff292d35), # header gradient start
    (0xd7228,1,0x7f0600fb,0x1c,0xffd9dce1), # search stroke
    (0xd7618,0x1d,0xff333b43,0x1c,0xff17191e), # timetable header
    (0xd7678,0x1d,0xffda2e11,0x1c,0xff17191e), # toolbar
]}
for name, offset, old_type, old_value in [
    ('bg_schedule_search_card',0x214,1,0x7f070098),
    ('bg_rounded_card_radius_8_search',0x194,5,0x801),
    ('bg_rounded_radius_6_border_for_subnetworks',0x26c,5,0x601),
    ('bg_rounded_radius_8_border_for_hints',0x278,5,0x801),
    ('bg_rounded_radius_8_border_next_journeys',0x278,5,0x801),
]:
    PATCHES['res/drawable/'+name+'.xml'] = [(offset,old_type,old_value,5,0x1201)] # 18dp

def patch_entry(data, changes):
    result = bytearray(data)
    for offset, old_type, old_value, new_type, new_value in changes:
        if struct.unpack_from('<HBBI', result, offset) != (8,0,old_type,old_value):
            raise ValueError(f'Unexpected resource value at {offset:#x}')
        struct.pack_into('<HBBI', result, offset, 8,0,new_type,new_value)
    return bytes(result)

def signature_entry(name):
    upper = name.upper()
    return upper == 'STAMP-CERT-SHA256' or (upper.startswith('META-INF/') and '/' not in upper[9:] and (upper.endswith(('.SF','.RSA','.DSA','.EC')) or upper == 'META-INF/MANIFEST.MF' or upper.startswith('META-INF/SIG-')))

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('input', type=pathlib.Path)
    parser.add_argument('output', type=pathlib.Path)
    args = parser.parse_args()
    for name, digest in EXPECTED.items():
        p = args.input / name
        if hashlib.sha256(p.read_bytes()).hexdigest() != digest:
            parser.error(f'Unsupported input: {name}')
        with zipfile.ZipFile(p) as z:
            if z.testzip() is not None:
                parser.error(f'Corrupt archive: {name}')
    with zipfile.ZipFile(args.input / 'base.apk') as z:
        for path, changes in PATCHES.items():
            patch_entry(z.read(path), changes)
    args.output.mkdir(parents=True, exist_ok=False)
    for name in EXPECTED:
        with zipfile.ZipFile(args.input / name) as src, zipfile.ZipFile(args.output / name, 'x') as dst:
            for entry in src.infolist():
                if signature_entry(entry.filename):
                    continue
                data = src.read(entry)
                if name == 'base.apk' and entry.filename in PATCHES:
                    data = patch_entry(data, PATCHES[entry.filename])
                dst.writestr(entry, data)
        with zipfile.ZipFile(args.output / name) as z:
            if z.testzip() is not None:
                raise RuntimeError(f'Output CRC error: {name}')
    print('17 resource values patched. Three unsigned APKs generated; zipalign and apksigner are required before installation.')

if __name__ == '__main__':
    main()
