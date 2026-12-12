import unittest
import yaml
from validate_metadata import validate, validate_tree
from pathlib import Path
from test_ci_policy import Repository

FORM = """name: Request
description: Suggest a feature
labels: [enhancement]
body:
  - type: textarea
    id: goal
    attributes:
      label: Goal
    validations:
      required: true
"""


class MetadataValidationTest(unittest.TestCase):
    def test_valid_forms_and_config(self):
        validate(FORM)
        validate("blank_issues_enabled: false\ncontact_links:\n  - name: Help\n    url: https://example.invalid\n    about: Get help\n", config=True)
        validate_tree(Path(__file__).resolve().parents[1])

    def test_invalid_yaml_structure_duplicate_ids_and_keys(self):
        for text in ("name: [", "{}", FORM.replace("textarea", "invented"), FORM.replace("required: true", 'required: "true"'), FORM + "name: duplicate\n", FORM.replace("body:", "wrong:"), FORM + FORM[FORM.index("  - type:"):], FORM.replace("label: Goal", "label: &label Goal")):
            with self.assertRaises((ValueError, yaml.YAMLError)):
                validate(text)

    def test_invalid_dropdown_and_checkbox_options(self):
        for kind in ("dropdown", "checkboxes"):
            with self.assertRaises(ValueError):
                validate(FORM.replace("textarea", kind))


class MetadataTreeTest(Repository):
    def test_validate_committed_blobs_without_following_symlinks(self):
        head = self.change(".github/ISSUE_TEMPLATE/good.yml", FORM)
        validate_tree(self.root, head)
        bad = self.change(".github/ISSUE_TEMPLATE/bad.yml", "body: []")
        with self.assertRaises(ValueError):
            validate_tree(self.root, bad)


if __name__ == "__main__":
    unittest.main()
