---
name: intent-review
description: >
  Makes one private slide deck that presents a finished feature by its intent: how to use it, the problem it solves and
  the critical architecture decisions. Use when the last ticket of a feature is done, or when asked to present or
  explain a feature, a branch or a pull request without reading its code.
---

# /intent-review

The audience is a developer deciding whether the feature was built the right way, and anyone that developer shows the
deck to. It has to make sense to someone who hasn't followed the work. Another review covers the code.

Make one deck per feature, when the whole feature is finished. A stage, a pass, a pull request or a playtest doesn't get
one, unless someone asks for it.

## What goes in it

Shape the deck around the feature. No slide is required, and there is no fixed number or order.

- Open with what helps most to understand the feature. For a mob framework that is the code that defines a new mob, for
  a menu it is the menu.
- Show more than you write: pictures, working examples, short code samples and diagrams. Use real screenshots and code
  that exists in the repository.
- For an unusual solution, show the problem, why the usual way failed, and how this one works.
- Include the critical architecture decisions, each with what was turned down and why. A decision is critical when
  changing it later would be expensive.
- Say what can't be undone, such as dropped data or anything players lose, when there is something.
- Ask a question only when a real one is open, with your recommendation.

Leave out lists of what was added, removed or changed, and tours of files and classes.

## Making it

1. Read the feature's tickets and pull requests, and the parts of the code that carry a decision. Look up every number
   and claim. When the reason for a decision isn't written anywhere, say so on the slide instead of guessing one.
2. Decide what someone should understand after the deck, and pick the slides that get them there.
3. Look for a deck with the feature's main ticket in its title first, and update it if it exists. Otherwise create one
   with the Slides type, titled with the feature's name in plain words and that ticket, such as
   `Mobs in code (CLANS-123)`.
4. Keep one idea per slide, with about 40 words besides the code. A code sample fits on one slide, about 12 lines, and
   shows only what the reader would write. Sources and exact figures go in the speaker notes.
5. Animate only what explains something, such as a flow that moves or steps that arrive in order. It plays by itself
   within about a second, and the still slide has to make sense too.
6. Look at every slide once, and fix text that is cut off, tiny or overlapping.
7. When the deck turned up a decision or an open question that isn't written down, add it to the feature's ticket, or to
   its pull request while that is open, without mentioning the deck.
8. Hand over the link in the conversation. When the feature changes what a slide says, update the same deck.

Copy `deck.css` from this folder as it is. `slides.html` holds example slides to pick from: copy the ones that fit,
replace the capitals, and combine or change them when the feature needs something else. The look is light: pale blue
pages, a blue slide for a strong statement, and yellow for the one thing that needs attention. The faces are Space
Grotesk, Inter and JetBrains Mono for code. Without the Slides type, write one self-contained HTML file outside the
repository, with the same styles.

Keep it cheap. One session makes the deck, without helper agents, and reads only the parts of the diff that a decision
rests on.

The deck starts private, and its owner decides who sees it. Never put its link in the repository, a pull request, a
ticket or a comment, and never widen who can open it.

## Showing alternatives

When the point is to pick between options, make a page to look at and try instead of a deck:

- The options stand side by side as visuals, each with a short label.
- Controls switch between them where that helps, such as size, colour or state.
- The page says what is picked and what is still open.
- Earlier rounds stay at the bottom, small. Each new round updates the same page.
