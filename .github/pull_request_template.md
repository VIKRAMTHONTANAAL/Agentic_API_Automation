## Summary
<!-- Ticket link(s), what changed and why -->

## Test plan
- Plan: `docs/test-plans/<service>/<service>-test-plan.md`
- Xray CSV: `docs/test-plans/<service>/<service>-xray-testcases.csv`

## Verification
- [ ] Local run: `environment=staging CUCUMBER_TAGS='@<service> and @wip' ./gradlew apiRun`
- [ ] GitHub Actions run(s) linked
- [ ] New scenarios start `@wip`; only scenarios seen passing were promoted

## Sensitive files
- [ ] `config.yml` changed (both `staging:` and `ci:` updated, secrets blank)
- [ ] `.github/workflows/` changed
