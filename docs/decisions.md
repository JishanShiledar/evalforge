# Decisions

## 1. Test through the product API, not the AI provider directly (29 Nov 2026)

EvalForge calls NoteMind's `POST /api/runs`, not Gemini.

- This tests what users really get: the prompt, the model settings and NoteMind's own answer check together.
- No AI key in this repo. The key stays inside NoteMind.
- The same harness works for any model NoteMind switches to.

## 2. Facts and thresholds instead of exact matches (29 Nov 2026)

AI wording changes on every call. The scorer checks keywords, owner and due date, and the tests compare percentages with thresholds. See [evaluation strategy](evaluation-strategy.md).

## 3. Due dates as rules (29 Nov 2026)

Expected dates are rules like `plus:1` or `next:FRIDAY`, counted from the day of the run. Fixed dates would be wrong one day after recording.

## 4. Record and replay with WireMock (29 Nov 2026)

- Record mode saves each API answer to `src/test/resources/recordings/{version}/{case}-{attempt}.json`.
- Replay mode serves the saved answers through WireMock, matched on the `X-Eval-Case`, `X-Eval-Attempt` and `X-Prompt-Version` headers. NoteMind ignores these headers.
- CI only uses replay: free, about 10 seconds, the same result every time.
- The recording also stores the meeting date, so date rules give the same expected dates in replay as on the day of recording.

## 5. Run everything once, then test (29 Nov 2026)

`EvalSession` (a TestNG suite listener) collects all answers before the first test, and the tests only read them. Without this, every test class would call the AI again: slower, more expensive, and each test would see different answers.

## 6. A fresh Pro account per live run (29 Nov 2026)

Live and record runs sign up a new account and pay with NoteMind's test card. Pro has no daily limit, and its 200 credits cover the 38 calls of a run. No password needs to be stored anywhere.

## 7. Gate on the default prompt, injection checks on released prompts (29 Nov 2026)

- The quality gate applies to `v2`, the version users get by default.
- Prompt-injection checks apply to every released version (`eval.releasedVersions`).
- `v1` failed an injection case in the first evaluation and was retired as NoteMind's default, so it is now scored as a baseline only. Its numbers stay in the report to show the difference.

## 8. Pauses and retries in live runs (29 Nov 2026)

The free Gemini tier has rate limits, and the first live test saw one short failure on Google's side. Live runs pause 4 s between calls and retry a failed run twice after 10 s. Replay runs do neither.

## 9. Results page on GitHub Pages (29 Nov 2026)

`HtmlReportWriter` builds a plain HTML page (no JavaScript) from the same scores as the Markdown report. The `pages.yml` workflow rebuilds it from the recordings on every push and publishes it with GitHub Pages. Anyone can see the results without cloning the repo or reading CI logs.

## 10. Weekly live evaluation (29 Nov 2026)

CI replays answers recorded on one day, so it cannot see the provider changing the model. `live-eval.yml` runs the evaluation against the live API every Monday at 09:00 IST (and on demand). If the AI got worse, the gate fails and GitHub sends an email. It costs 38 free-tier AI calls and one test account a week.
