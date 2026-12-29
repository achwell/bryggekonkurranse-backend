# Demo data isolation and reset

Demo fixture accounts (`e1000000-0000-4000-8000-*`) and the demo organization (`00000000-0000-0000-0000-000000000001`) form a separate tenant. Fixture accounts cannot be assigned to another organization, and other accounts cannot be assigned to the demo organization. Competition visibility, entry writes, judging, competition copies, and organization changes enforce the same tenant boundary. Non-master admin user lists omit fixture accounts.

Demo reset is disabled by default and its scheduled trigger is disabled by default. Enable it only for a database dedicated to demo data:

```text
DEMO_DATA_RESET_ENABLED=true
DEMO_DATA_RESET_CRON=0 0 0 * * MON
```

The reset takes a MariaDB/MySQL named lock with zero wait, so another instance skips the run. It also skips the reset if fixture users are referenced by memberships, competitions, entries, judge assignments, panels, judging rounds, or judge-number rows outside the demo organization. These guards prevent a reset from deleting data that has crossed the tenant boundary.
