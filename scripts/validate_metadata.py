"""Practical GitHub issue-form validation; parse data only, never YAML constructors."""
import argparse
from pathlib import Path
import re
import subprocess
import yaml


class UniqueLoader(yaml.SafeLoader):
    pass


def mapping(loader, node, deep=False):
    result = {}
    for key_node, value_node in node.value:
        key = loader.construct_object(key_node, deep=deep)
        if key in result:
            raise ValueError("Duplicate YAML key")
        result[key] = loader.construct_object(value_node, deep=deep)
    return result


UniqueLoader.add_constructor(yaml.resolver.BaseResolver.DEFAULT_MAPPING_TAG, mapping)


def require(condition, message):
    if not condition:
        raise ValueError(message)


def nonempty(value):
    return isinstance(value, str) and bool(value.strip())


def validate(text, config=False):
    require(len(text.encode("utf-8")) <= 131072, "Issue form exceeds validation size limit")
    require(not any(isinstance(t, (yaml.tokens.AliasToken, yaml.tokens.AnchorToken)) for t in yaml.scan(text)), "YAML aliases/anchors are not supported")
    data = yaml.load(text, Loader=UniqueLoader)
    require(isinstance(data, dict), "Expected YAML mapping")
    if config:
        require(set(data) <= {"blank_issues_enabled", "contact_links"}, "Unknown issue configuration field")
        require("blank_issues_enabled" not in data or type(data["blank_issues_enabled"]) is bool, "blank_issues_enabled must be boolean")
        require(isinstance(data.get("contact_links", []), list), "contact_links must be a list")
        for link in data.get("contact_links", []):
            require(isinstance(link, dict) and all(nonempty(link.get(k)) for k in ("name", "url", "about")), "Invalid contact link")
        return
    require(set(data) <= {"name", "description", "title", "labels", "assignees", "projects", "type", "body"}, "Unknown top-level issue-form field")
    require(nonempty(data.get("name")) and nonempty(data.get("description")), "Issue form needs name and description")
    for key in ("title", "type"):
        require(key not in data or nonempty(data[key]), f"Invalid {key}")
    for key in ("labels", "assignees", "projects"):
        if key in data:
            require(isinstance(data[key], (str, list)) and bool(data[key]), f"Invalid {key}")
            if isinstance(data[key], list):
                require(all(nonempty(v) for v in data[key]), f"Invalid {key} entry")
    body = data.get("body")
    require(isinstance(body, list) and bool(body), "Issue form needs a nonempty body")
    ids = set()
    require(any(isinstance(field, dict) and field.get("type") != "markdown" for field in body), "Issue form needs an input field")
    for field in body:
        require(isinstance(field, dict) and set(field) <= {"type", "id", "attributes", "validations"}, "Invalid body field")
        kind = field.get("type")
        require(kind in {"markdown", "input", "textarea", "dropdown", "checkboxes", "upload"}, "Unknown field type")
        attributes = field.get("attributes")
        require(isinstance(attributes, dict), "Field attributes must be a mapping")
        if kind == "markdown":
            require(nonempty(attributes.get("value")), "Markdown field needs value")
        else:
            identifier = field.get("id")
            require(isinstance(identifier, str) and re.fullmatch(r"[A-Za-z0-9_-]+", identifier) and identifier not in ids, "Field IDs must be unique valid strings")
            ids.add(identifier)
            require(nonempty(attributes.get("label")), "Input field needs label")
        validations = field.get("validations", {})
        require(isinstance(validations, dict) and set(validations) <= {"required"}, "Invalid field validations")
        require("required" not in validations or type(validations["required"]) is bool, "required must be boolean")
        if kind in {"dropdown", "checkboxes"}:
            options = attributes.get("options")
            require(isinstance(options, list) and bool(options), "Selection needs options")
            if kind == "dropdown":
                require(all(nonempty(v) for v in options), "Dropdown options must be strings")
                require("multiple" not in attributes or type(attributes["multiple"]) is bool, "multiple must be boolean")
                if "default" in attributes:
                    require(type(attributes["default"]) is int and 0 <= attributes["default"] < len(options), "Invalid dropdown default")
            else:
                for option in options:
                    require(isinstance(option, dict) and nonempty(option.get("label")), "Checkbox option needs label")
                    require("required" not in option or type(option["required"]) is bool, "Checkbox required must be boolean")


def validate_tree(repo, revision="HEAD"):
    # Inspect committed blobs, including mode; never follow filesystem symlinks.
    raw = subprocess.check_output(["git", "ls-tree", "-rz", revision, "--", ".github/ISSUE_TEMPLATE"], cwd=repo)
    for entry in raw.split(b"\0"):
        if not entry:
            continue
        header, name = entry.split(b"\t", 1)
        mode, kind, oid = header.split()
        path = name.decode("utf-8", errors="strict")
        if not re.fullmatch(r"[.]github/ISSUE_TEMPLATE/[^/]+[.]yml", path):
            continue
        require(mode == b"100644" and kind == b"blob", "Issue forms must be regular non-executable files")
        text = subprocess.check_output(["git", "cat-file", "blob", oid.decode()], cwd=repo).decode("utf-8", errors="strict")
        validate(text, config=path.endswith("/config.yml"))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", default=".")
    parser.add_argument("--revision", default="HEAD")
    args = parser.parse_args()
    validate_tree(args.repo, args.revision)
    print("Issue-form YAML and structure validation passed")
