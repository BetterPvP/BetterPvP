---
name: intent-review
description: >
  Makes a short private slide deck that explains a big pull request by its intent: what changes, why, the decisions and
  what they cost. Use when your own pull request is big as AGENTS.md defines it, or when asked to explain a pull
  request, a branch or an initiative without reading its code.
---

# /intent-review

The reader is a developer who knows the network and decides whether the change should happen. Another review covers the
code. The deck takes two to three minutes to read.

1. Read the ticket, the pull request, the pull requests merged into its branch, its checks and the parts of the diff
   that carry a decision. Look up every number and claim. When the reason for a decision isn't written anywhere, say so
   on the slide instead of guessing one.
2. Make the deck, eight slides at most, titled `Intent review: <ticket or pull request number> <subject>`. Look for one
   with that number first, and update it if it exists. Leave out a slide that has nothing to say.

   | Slide | What it answers |
   |---|---|
   | Outcome | What is different afterwards, the risk level, and whether it is ready to merge |
   | Why | The problem, with one number if there is one |
   | Before and after | The flow as it was and as it becomes, drawn |
   | Decisions | At most four: what was chosen, instead of what, why, and the price |
   | What cannot be undone | Dropped data, migrations, money, anything players lose |
   | Rollout | The order, and what breaks when it is wrong. Only when the order matters |
   | Your call | The open questions, each with a recommendation, then what is left before the merge |

3. Keep it light. One idea per slide, about 40 words, no code, file lists or class names. Name a table or a service only
   when the decision is about it. Sources and exact figures go in the speaker notes.
4. Animate only what explains something: a flow that moves, steps that arrive in order, an amount that shrinks. It plays
   by itself within about a second, and the still slide has to make sense too.
5. Look at every slide once, and fix text that is cut off, tiny or overlapping.
6. When you wrote the pull request, add any decision or open question the deck turned up to its "Decisions and
   assumptions", without mentioning the deck.
7. Hand the link to the person who asked for it, in the conversation. When the pull request changes what a slide says,
   update the same deck.

Build it as a private artifact with the Slides type. Copy `deck.css` from this folder as it is, copy the slides you need
from `slides.html`, and replace the capitals. The look is light: pale blue pages, a blue first and last slide, and yellow
for the one thing that needs attention. The faces are Space Grotesk and Inter. Without the Slides type, write one
self-contained HTML file outside the repository, with the same styles.

Keep it cheap. One session makes the deck, without helper agents, in one pass and one look. Don't design new layouts,
and read only the parts of the diff that a decision rests on.

The deck stays private. Never put its link in the repository, a pull request, a ticket or a comment, and never widen who
can open it.
