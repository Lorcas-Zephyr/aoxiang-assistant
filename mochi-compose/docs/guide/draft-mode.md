# Draft mode

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/draft-mode.md)

Draft mode has a coding assistant settle the screens, focal points, and trade-offs with the user before writing code, captured as a wireframe draft. It addresses a common failure: an assistant that skips design decisions assembles screens from the examples or the starter, and the resulting apps look alike and feel templated.

This page is the single source of rules for draft mode. [AGENTS.md](../../AGENTS.md), the README, and consumer projects' development notes only link here; when the process changes, change it here.

## Turning it on and off

- On: the user says `draft mode` or「草稿模式」.
- Off: the user says `skip draft` or「跳过草稿」, and the assistant starts implementing directly.
- Reminder: when building an app with Mochi, if the task creates an app, adds screens, or redesigns UI and the user has not supplied a design, the assistant mentions draft mode in one sentence in its first reply of the session. Remind once per session, and not for bug fixes, copy changes, or small adjustments. If the user does not turn it on, carry on and do not bring it up again, but still write down each new screen's main job, visual focal point, and what it leaves out before coding it (see [AGENTS.md](../../AGENTS.md)).

## Process

1. **Check for an explicit design.** A mockup, screenshot, Figma link, or a description that spells out the screens and primary actions counts. If there is one, skip the questions and go to step 3.
2. **Ask.** Ask everything in one message, at most five questions, each with a recommended answer; a reply of "default" accepts the recommendations. Pick the ones relevant to the task:
   - who uses it, and in what situation;
   - the one thing users do most after opening the app;
   - the real content and data to show: whether there are images, roughly how many items;
   - style: dark or light, primary color, appearance (default, iOS, Nothing). If the project already configures `MochiTheme`, read it instead of asking;
   - anything explicitly unwanted.
3. **Decide before drawing.** For each screen, write down its visual focal point and what it deliberately leaves out. Let content decide the layout: find the screen type in [layout from content](layout-patterns.md) and pick a layout from there; do not lift layouts from the demo pages or `MochiAppStarter`. One visual focal point per screen.
4. **Draft.** Copy the [template](../draft/mochi-draft.html) to `design/draft.html` in the project and edit only its description block, never the rendering code. The draft covers:
   - the screen list and how screens connect (`->`, with the main transition written on the arrow);
   - each screen's focal point and what it leaves out (`!`);
   - key states such as empty, loading, error, and in progress, drawn as state frames of the same screen with `~`. Skip states the app does not have;
   - style: `@app`, `@accent`, and `@mode` follow the app's theme;
   - open questions, written as to-be-decided items (`?`).

   Send the file to the user when it can be previewed directly, and state this version's main trade-offs and open items in the same message.
5. **Iterate until confirmed.** Revise the description block and resend for each round of feedback. Once confirmed, the draft stays in the project as the reference for later sessions.
6. **Implement from the draft.** See the next section.

## What a draft decides, and what it does not

A draft records decisions agreed with the user. It is not a visual design, nor a blueprint to reproduce pixel for pixel.

| Decided by the draft | Not decided by the draft |
| --- | --- |
| Which screens exist and how they connect | Exact sizes and spacing |
| Each screen's visual focal point | Color details |
| What each screen leaves out | Which component to use and how to write it |
| Open items | Final copy, icons, and numbers |

When implementing:

- Do not reproduce the draft pixel for pixel. A block states what a place needs, not that the matching component must be used. Choose components and layout again under the [application integration guide](application-integration.md) and [design principles](design-principles.md), and adjust to the real content.
- Copy, icons, and numbers in the draft are placeholders; replace them with the app's real content.
- Ask the user about open items, or decide them from the facts and explain the decision on delivery.
- If the draft turns out wrong during implementation (more data than expected, a state that does not exist), update the draft first, then the code. Never drift from it silently.
- In later sessions, read `design/draft.html` before changing UI.

## Template

The template is a single HTML file with no external dependencies; open it in a browser. Drag to pan, scroll or pinch to zoom, and double-click to fit all screens.

Screens are drawn at real dp sizes: 360 × 780, 16 horizontal padding, and section spacing matching `MochiDefaults.SectionSpacing` and `MochiDefaults.StageSpacing`. The syntax and block list live in the comment at the top of the template (in Chinese); the template is authoritative.

## Keeping it current with the library

- Blocks are named by meaning and not bound to component parameters. When a new component introduces new screen semantics (a new control shape or overlay type), add a block to the template's `BLOCKS` and update the block list at the top of the file.
- When sizes change in the guidelines (spacing tokens, list row height, button sizes), update the template to match.
- The question list and the process are maintained only on this page.

## Using it in your own project

This repository's `AGENTS.md` applies only inside the Mochi repository; assistants in consumer projects never read it. Add the following to your project's `AGENTS.md` or `CLAUDE.md`. If the repository is not reachable, copy this page and the template into the project and point the links at the local files.

```markdown
## Mochi draft mode

- This project uses Mochi Compose. When a task creates an app, adds screens, or redesigns UI and the user has not supplied a design, mention in one sentence in the first reply of the session that saying "draft mode" produces a wireframe draft before any code. Remind once per session.
- When the user says "draft mode" or「草稿模式」, follow https://github.com/feice11/mochi-compose/blob/main/docs/guide/draft-mode.md: ask first if there is no explicit design, then draft in design/draft.html using the template https://github.com/feice11/mochi-compose/blob/main/docs/draft/mochi-draft.html, and write code only after the user confirms. If the user says "skip draft", start directly.
- A draft decides screens, focal points, trade-offs, navigation, and open items only. Do not reproduce it pixel for pixel; choose components and layout again under the Mochi application integration guide.
- Read design/draft.html (if present) before changing UI.
```
