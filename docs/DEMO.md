# Demo script

About 15 minutes. One application gets rejected and then approved after an appeal, and on the way you meet six of the seven processes. The [README](../README.md#run-the-demo) has shorter tours of single processes.

## Before you start

1. Start with fresh data:

   ```powershell
   docker compose --profile demo down -v
   ```

   ```powershell
   docker compose --profile demo up -d --build --wait
   ```

2. Have two small files ready (PDF, JPEG or PNG). They stand in for a proof of ownership and photos.
3. Open two windows that don't share a sign-in: a normal one for Alice, and a private one for the staff. Sign out between the staff roles. Every password is `demo`.
4. Open the emails in a third tab: <http://localhost:8026>.
5. Don't be too brief: comments and reasons need at least 10 characters.

Deadlines are minutes instead of weeks. Most tasks only become overdue if you are slow, and after 15 minutes the supervisor `sam` gets a task about the delay. These deadlines change the story:

| Act | After | What happens |
|---|---|---|
| 2 | 10 minutes | Alice sent no documents, so the application is rejected. Start again with fresh data. |
| 3 | 4 minutes | Nobody scheduled the visit, so the task goes from `ivan` to `sam`, who picks another team. |
| 4 | 10 minutes | Alice didn't appeal, so the rejection is final. Start again with fresh data. |
| 4 | 5 minutes | The panel didn't agree, so `charles` decides alone. |

## Act 1: What is running (1 minute)

1. Sign in as `adam`. *Processes* lists all seven processes and what they are working on right now.
2. Open *Permit application*, then the only case, and choose the *Permit application* diagram.

**Say:** This is the BPMN file the engine runs, and you can open it in Camunda Modeler. The colors show where this case is. Nobody ever sees the engine's own screens.

## Act 2: Missing documents (3 minutes)

1. As `carol`, open *Group tasks* and claim *12 Mill Lane*. Alice forgot all documents. Write what is missing and ask for it.
2. Show the email in the mail tab.
3. As `alice`, open the application, upload both files and send them.
4. As `carol`, claim the task again and accept the documents.

**Say:** Carol clicked one button. The process saved her note, sent the email, started a deadline and waited for Alice.

## Act 3: Two things at once (3 minutes)

1. As `ivan`, claim *12 Mill Lane* and schedule a visit for the next minute.
2. As `ethan`, claim *12 Mill Lane* and recommend approval. The environment department is asked because a decision table says so: the site is in the flood zone.
3. As `oscar`, open *Cases* and the case. Choose the *Permit application* diagram and click the blue arrow at *Assess application*. The review is done, the inspection is running.
4. As `ivan`, open *My tasks*. The visit is there as soon as its time has come. Everything is fine.

**Say:** Inspection and review run side by side. Only when both are done, Oscar gets his task.

## Act 4: Rejected, appealed, approved (4 minutes)

1. As `oscar`, claim *Decide application* and reject it with a reason.
2. As `alice`, read the reason and appeal.
3. As `carol`, claim *Check admissibility* and let a panel vote.
4. Three of `paula`, `peter`, `petra` and `quinn` now have a vote under *My tasks*. Sign in as them until two have voted to approve the project. The third vote then disappears.
5. As `alice`, show the number of the permit, and the history of the whole case.

**Say:** The people who decide an appeal are never the ones who decided the application. And the engine stops asking as soon as the result is clear.

## Act 5: Almost three years later (1 minute)

1. As `adam`, open *Renewals* and click *Search now*. Two old permits expire soon.
2. Alice got an email. Bob's address doesn't work any more, so `carol` has a task to call him.

**Say:** A bad address isn't a technical failure. The process has a path for it, and a person takes over.

## Act 6: When something really breaks (4 minutes)

1. Turn off the mail server:

   ```powershell
   docker compose --profile demo stop mailpit
   ```

2. As `carol`, claim one of the questions and answer it. She notices nothing: her answer is saved.
3. The engine tries to send the email three times, one minute apart. After about three minutes it gives up. Use the time to open a file from [`processes/bpmn`](../processes/bpmn) in Camunda Modeler.
4. As `adam`, open *Processes*. *Send answer* is stuck. Open the case and find the red step in the diagram.
5. Turn the mail server on again:

   ```powershell
   docker compose --profile demo start mailpit
   ```

6. Click *Run again*. The email arrives, and the process is over.

**Say:** No work is lost, and nobody had to repair data by hand.

## If someone asks

| Question | Answer |
|---|---|
| Does it work on a phone? | Yes, and in the dark. Browser tests check both. |
| What if two people claim the same task? | The second one is told that a colleague was faster. |
| Can Oscar sign his own approval? | No. Above 250,000 euros a supervisor signs, and never the person who decided. |
| What if the site suddenly may not be built on? | `adam` declares a moratorium. Every open application gets a task for `sam`. |
| How much is tested? | At least 95% of lines and branches, of every BPMN process and of every decision table. The build fails below that. |
