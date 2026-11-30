"""Check Agent Skill metadata and folder names."""

import re
from pathlib import Path

import yaml

SKILLS = Path(__file__).resolve().parents[1] / "skills"
NAME = re.compile(r"[a-z0-9]+(?:-[a-z0-9]+)*")


def errors_for(skill):
    text = skill.read_text(encoding="utf-8")
    first, _, remainder = text.partition("\n")
    metadata, separator, body = remainder.partition("\n---\n")
    if first != "---" or not separator or not body.strip():
        return ["expected YAML frontmatter and skill instructions"]
    try:
        fields = yaml.safe_load(metadata)
    except yaml.YAMLError:
        return ["invalid YAML frontmatter"]
    if not isinstance(fields, dict):
        return ["frontmatter must be a YAML mapping"]

    errors = []
    name = fields.get("name")
    if not isinstance(name, str) or len(name) > 64 or not NAME.fullmatch(name):
        errors.append("name must use lowercase letters, digits, and single separating hyphens")
    elif name != skill.parent.name:
        errors.append("name must match the skill folder")
    description = fields.get("description")
    if not isinstance(description, str) or not description.strip() or len(description) > 1024:
        errors.append("description must be a non-empty string of at most 1024 characters")
    return errors


def main():
    folders = sorted(path for path in SKILLS.glob("*") if path.is_dir() and not path.name.startswith("."))
    if not folders:
        print("No skill folders found.")
        return 1
    errors = []
    for folder in folders:
        skill = folder / "SKILL.md"
        if not skill.is_file():
            errors.append(f"skills/{folder.name}: missing SKILL.md")
            continue
        errors.extend(f"skills/{folder.name}/SKILL.md: {error}" for error in errors_for(skill))
    if errors:
        print("\n".join(errors))
        return 1
    print(f"Skill validation passed for {len(folders)} skills.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
