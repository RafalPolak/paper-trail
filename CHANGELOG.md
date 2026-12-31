# Changelog

What changed for the people who use or run Paper Trail. Version numbers follow [Semantic Versioning](https://semver.org): the first number changes when an upgrade needs work on your side, the second for new features, the third for fixes.

## 1.0.1 (2026-12-31)

**For administrators**
- The Docker images install the latest security fixes of their system packages. This closes four known vulnerabilities rated high, none of them in Paper Trail itself. To get the fixes, build the images again: `docker compose --profile demo up -d --build`.

**Behind the scenes**
- Small updates of Angular Material and the build tools.

## 1.0.0 (2026-12-30)

The first complete version.

**For applicants**
- Ask the office a question and read the answer.
- Get verified once, then apply for permits: upload documents, pay the fee (simulated), report repairs, and withdraw.
- See the history of a case, and get an email when the office needs something or has decided about an application.
- Appeal against a rejection.
- Get a reminder before a permit expires.

**For the staff**
- One inbox for all tasks, with a form for each kind of task and a deadline.
- Case pages with the history, notes, reviews and the live process diagram.
- Clerks, inspectors, departments, case officers, supervisors and the appeals board each see only what their role allows.

**For administrators**
- See which processes run, find stuck steps and run them again.
- Declare a moratorium, and start the search for expiring permits by hand.

**Behind the scenes**
- Seven BPMN processes and three decision tables on an embedded Operaton 2.2.3.
- The whole system starts with one Docker command, with demo users and data.
- Builds fail below 95% coverage of the code, of every process and of every decision table.
- The log tells the story of every case, without personal details.

**Good to know:** the Docker setup is made for one machine and has public passwords. Before anybody else can reach it, work through [this list](docs/OPERATIONS.md#before-you-put-it-on-a-network).
