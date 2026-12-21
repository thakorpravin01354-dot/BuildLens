# Contributing to BuildLens

Start with a short synthetic log. Include the expected category and line number and a similar log that should stay unmatched. Search existing issues first. Do not post private logs, credentials, account identifiers or proprietary paths.

For a new rule, edit the rule list in Analyzer.java and tests/cases.tsv in the same order. Update the expected count in tests/Check.java, add a negative case, and run `sh tests/check.sh`. Prefer bounded patterns. Check duplicates and long inputs. Keep analysis local.

For interface changes, describe the Android version, screen size, font scaling, and behavior before and after. Test the built-in sample, local import, empty input and oversized rejection.

Keep pull requests focused. List which checks ran and any device testing that is still pending. Contributions to the original app code use the MIT license.
