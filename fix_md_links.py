import re
import os
from pathlib import Path
from urllib.parse import unquote, quote

ROOT = Path("Docs").resolve()
MD_FILES = list(ROOT.rglob("*.md"))
ALL_FILES = [p.resolve() for p in ROOT.rglob("*") if p.is_file()]
FENCE = re.compile(r"(```.*?```|~~~.*?~~~)", re.S)
LINK = re.compile(r'(!?\[[^\]]*\]\()(<[^>]*>|[^\s)]+)(\s+(?:"[^"]*"|\'[^\']*\'|\([^)]*\)))?(\))')
fixed = 0
unchanged = 0
unresolved = []

def resolve_target(source, raw):
    raw = raw.strip()
    if not raw or raw.startswith(("#", "//")):
        return None
    if re.match(r"^[a-zA-Z][a-zA-Z0-9+.-]*:", raw):
        return None
    target = raw[1:-1] if raw.startswith("<") and raw.endswith(">") else raw
    path_part, separator, suffix = target.partition("#")
    path_part, query_sep, query = path_part.partition("?")
    if not path_part:
        return None
    decoded = unquote(path_part)
    direct = (source.parent / decoded).resolve()
    if direct.is_file():
        return direct
    parts = Path(decoded.lstrip("/")).parts
    candidates = [
        p for p in ALL_FILES
        if len(p.parts) >= len(parts)
        and tuple(x.lower() for x in p.parts[-len(parts):]) == tuple(x.lower() for x in parts)
    ]
    if len(candidates) == 1:
        return candidates[0]
    if not candidates:
        candidates = [
            p for p in ALL_FILES
            if p.name.lower() == Path(decoded).name.lower()
        ]
    if len(candidates) == 1:
        return candidates[0]
    return None

for source in MD_FILES:
    content = source.read_text(encoding="utf-8")
    original = content

    def replace_link(match):
        global fixed, unchanged
        prefix, destination, title, closing = match.groups()
        was_angle = destination.startswith("<")
        raw = destination[1:-1] if was_angle else destination
        target = resolve_target(source, raw)
        if target is None:
            if raw and not raw.startswith(("#", "http://", "https://", "mailto:")):
                unresolved.append((source.relative_to(ROOT), raw))
            unchanged += 1
            return match.group(0)
        relative = os.path.relpath(target, source.parent).replace(os.sep, "/")
        encoded = quote(relative, safe="/-._~")
        _, hash_sep, fragment = raw.partition("#")
        _, query_sep, query = raw.partition("?")
        if query_sep:
            encoded += "?" + query.split("#")[0]
        if hash_sep:
            encoded += "#" + fragment
        if encoded == raw:
            unchanged += 1
            return match.group(0)
        fixed += 1
        new_destination = f"<{encoded}>" if was_angle else encoded
        return prefix + new_destination + (title or "") + closing

    parts = FENCE.split(content)
    for i in range(0, len(parts), 2):
        parts[i] = LINK.sub(replace_link, parts[i])
    content = "".join(parts)

    if content != original:
        source.write_text(content, encoding="utf-8")

print("\nMarkdown link repair completed.")
print(f"Files scanned: {len(MD_FILES)}")
print(f"Links corrected: {fixed}")
print(f"Links unchanged: {unchanged}")

if unresolved:
    print(f"\nUnresolved or ambiguous links: {len(unresolved)}")
    for file, link in unresolved:
        print(f"  {file}: {link}")
else:
    print("\nNo unresolved links found.")
