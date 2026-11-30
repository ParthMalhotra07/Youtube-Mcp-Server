"""Validate Second Brain frontmatter and Obsidian wikilinks."""

import re
from pathlib import Path

import yaml

BRAIN = Path(__file__).resolve().parents[1] / "brain"
PARA = ("inbox", "projects", "areas", "resources", "archive")
REQUIREMENT = re.compile(r"(?:FR|NFR|SK|SB|SE|TQ|BR)-\d+")
WIKILINK = re.compile(r"\[\[([^\]\n]+)\]\]")


def frontmatter_errors(text):
    first_line, _, remaining = text.partition("\n")
    frontmatter, separator, _ = remaining.partition("\n---\n")
    if first_line != "---" or not separator:
        return ["missing YAML frontmatter"]
    try:
        fields = yaml.safe_load(frontmatter)
    except yaml.YAMLError:
        return ["invalid YAML frontmatter"]
    if not isinstance(fields, dict):
        return ["frontmatter must be a YAML mapping"]

    errors = []
    title = fields.get("title")
    if not isinstance(title, str) or not title.strip():
        errors.append("title must be a non-empty string")
    requirements = fields.get("requirements")
    if not isinstance(requirements, list) or any(
        not isinstance(item, str) or not REQUIREMENT.fullmatch(item)
        for item in requirements
    ):
        errors.append("requirements must be a list of requirement IDs, such as FR-15")
    return errors


def validate():
    errors = [f"missing folder: brain/{name}" for name in PARA if not (BRAIN / name).is_dir()]
    errors.extend(
        f"missing file: brain/{name}"
        for name in ("index.md", "log.md", "schema.md")
        if not (BRAIN / name).is_file()
    )
    notes = sorted(BRAIN.rglob("*.md"))
    paths = {note.relative_to(BRAIN).with_suffix("").as_posix() for note in notes}
    names = {}
    for note in notes:
        names[note.stem] = names.get(note.stem, 0) + 1

    for note in notes:
        relative = note.relative_to(BRAIN)
        text = note.read_text(encoding="utf-8")
        if relative.parts[0] in PARA and note.name != "README.md":
            errors.extend(f"brain/{relative}: {error}" for error in frontmatter_errors(text))
        for raw_link in WIKILINK.findall(text):
            target = raw_link.split("|", 1)[0].split("#", 1)[0].strip().removesuffix(".md")
            if target and target not in paths and names.get(target, 0) != 1:
                errors.append(f"brain/{relative}: unresolved or ambiguous wikilink [[{raw_link}]]")

    if errors:
        print("\n".join(errors))
        return 1
    print(f"Second Brain validation passed for {len(notes)} Markdown files.")
    return 0


if __name__ == "__main__":
    raise SystemExit(validate())
