# Layout from content

[Guides](../../README.md#guides)  /  [简体中文](../zh_CN/guide/layout-patterns.md)

This guide explains how to derive a screen's layout from its content instead of lifting one from the demo pages or the starter. The [application integration guide](application-integration.md) answers "which component"; this page answers "what should this screen look like".

The screen types below are starting points for thinking, not templates. Each lists two or three layouts with the conditions they suit. Pick one based on the real content, or combine them into something new; never add content just to fill out a layout.

## Answer three questions first

1. **Is this screen about one object or a set of objects?** Give one object (a recording, a bill, a song) a stage; give a set (a list of recordings or bills) order.
2. **Is the user mainly looking or doing?** When looking, the content is the focal point and controls move to the edges. When doing, the primary action is the focal point and explanatory text drops to secondary type.
3. **What is the one thing users do most?** It decides where the visual focal point goes and how large the primary button is. Other actions shrink, move back, or go into a menu in order of frequency.

Then see which type below comes closest.

## Keep the page balanced

A common problem is a top-heavy page: a large title, a header image and a row of buttons at the top, then a line or two of text and a lot of empty space. Check these points.

- **Let the content lead.** Large titles are for root pages. On a detail page the photo, amount or name matters most, so keep the title in the top bar.
- **Put one heavy thing in the upper half.** With a header image or a big number there, leave out the large title, slogan and stat cards.
- **Move the most-used action down.** Record, play and create belong in the lower half, within reach of a thumb, or in a `MochiFloatingActionButton`. Keep the top bar for done, search and more.
- **Do not stack sparse content at the top.** If a page holds one object or one action, place it slightly above the middle, or center a `MochiEmptyState`.
- **Avoid big jumps in text size.** Step down through a middle size before body text. Do not go straight from 34sp to 13sp.

When in doubt, shrink a screenshot to thumbnail size. If all you see is a dark patch at the top, reduce the title or move the actions down.

## Action stage

Timers, recorders, cameras, remotes, connection toggles. The screen exists for one frequent action.

- **Focal point**: the primary action button, or the readout it drives.
- **Layout A, centered stage**: the readout or state sits in the center, `MochiHeroIconButton` sits in the thumb-reachable lower half, flanked by `48dp` `MochiIconButton` controls. Suits a single action with simple state.
- **Layout B, full-bleed viewfinder**: the content (camera preview, waveform) fills the screen, and controls float in a bottom `MochiFloatingToolbar` or a row of icon buttons. Suits cases where the content itself is the feedback.
- **Layout C, readout above, controls below**: a large readout in the upper half and grouped adjustment controls (`MochiButtonGroup`, `MochiSlider`) in the lower half. Suits remotes and tuning that need continuous adjustment.
- **Template smells**: a row of stat cards above the stage; a "see more" list card under the primary button; the primary action written as a full-width text button.

## Readouts and status

Dashboards, health data, network speed, balances, weather. Users open the screen to read one or a few numbers.

- **Focal point**: the most important number, set in large type directly on the background.
- **Layout A, one primary readout**: one large readout, a line of secondary context, then the trend (`MochiLineChart`, `MochiBarChart`). Suits screens with one key metric.
- **Layout B, primary plus a few secondary readouts**: two or three small readouts side by side under the primary one, separated by type scale rather than card frames. Suits one key metric with two or three related ones.
- **Layout C, grouped list**: when there are many equally important metrics, group them by category with `MochiListSection` and put values in the trailing `value`. The screen is then closer to settings and forms; do not invent a large readout.
- **Template smells**: four equal metric cards in a grid; a colored icon tile next to every number; readouts that jump instantly instead of using `MochiCounterText`.

## Media and works

Players, photo details, the header of an article or product page. The content itself is the focal point.

- **Focal point**: the cover, image, or video.
- **Layout A, centered cover**: the cover centered in the upper half, title and artist below, playback controls under that. Suits music and podcasts.
- **Layout B, full-width header image**: the image spans the page width and extends under the status bar (`MochiStretchyHeader`), with the body scrolling below. Suits articles, places, and products.
- **Layout C, full-screen viewing**: media fills the screen, and controls and titles appear on tap. Suits photo and video browsing (`MochiLightbox`).
- **Template smells**: a card around the cover; title, subtitle, tags, and rating all stacked under the cover; entering from a list without a `mochiNavSource` morph from the source.

## Content streams

Feeds, chat, reading, timelines. The user is browsing continuously.

- **Focal point**: the content itself, with no single focus; rhythm matters more than a focal point.
- **Layout A, continuous full-width stream**: items separated by spacing and hairlines, without a card per item. Suits text-first reading and timelines.
- **Layout B, media-first stream**: each item leads with an image and text follows. Suits photo and video content.
- **Layout C, conversation**: bubbles on either side and a `MochiComposerBar` at the bottom. Only for real conversations.
- **Template smells**: every item is a card with avatar, title, excerpt, and three action buttons; a row of category chips on top when there is only one kind of content; a long list without a lazy scaffold.

## Collections and management

Files, notes, contacts, subscriptions, tasks. The user finds, picks, and organizes within a set of similar objects.

- **Focal point**: the list itself; finding the target matters more than looks.
- **Layout A, grouped list**: `MochiListSection` or `mochiListSection` grouped by time, category, or letter, with `MochiIndexBar` for long rosters. Suits text-first items.
- **Layout B, grid**: use a grid when items are told apart by thumbnails, such as photos or app icons.
- **Layout C, list plus primary action**: when creating is the most frequent action, float a `MochiFloatingActionButton` over the list or put it in the top bar.
- **Notes**: search, filters, and sorting belong in the top bar or search bar (`MochiSearchBar`, `MochiBarIconDropdown`), not in a toolbar card above the list. A list that fits on one screen does not need search.
- **Template smells**: a welcome banner above the list; every row with a subtitle, icon tile, and trailing pill; segmented filters over three items.

## Details

An object's attributes and actions: a transaction, a device, a contact.

- **Focal point**: the object's identity (name, image, amount), then its attributes.
- **Layout A, identity above, attributes below**: an unboxed identity block at the top, one or two `MochiListSection` groups of key-value attributes below, destructive actions in the last group.
- **Layout B, expanded from the source**: enter with a whole-page `mochiNavSource` morph from the list card, keeping the card's visual elements at the top so the user sees it is the same object.
- **Template smells**: one card per attribute; a card around the identity block; every possible action as a button at the bottom of the page.

## Settings and forms

Preferences, profile editing, creating an item.

- **Focal point**: none; order is the focal point.
- **Layout A, grouped list**: `MochiListSection` grouped by topic, with switches, choices, and sliders as list rows (`MochiListRow`, `MochiListSliderRow`, `MochiListPickerRow`).
- **Layout B, stepped form**: when there are many fields with dependencies, split them into steps that each ask one thing.
- **Notes**: use the compact top bar when outside-card section headings exist (see the integration guide); put save actions in the top bar rather than a full-width bottom button.
- **Template smells**: colored icon tiles on rows outside the top-level directory; an explanatory paragraph before every group; a card around a single switch.

## Empty states and first use

A list with no content yet, a feature not yet enabled, a search with no results.

- **Focal point**: one sentence of explanation and one action that resolves it.
- **Layout**: use `MochiEmptyState` with an icon, a title, one line of message, and at most one action, centered on the background. For no search results, say what was not found and add no button.
- **Template smells**: a large illustration with three paragraphs; both "Learn more" and "Get started" buttons; three onboarding screens explaining features on first launch.

## One feature, different layouts

Layout follows content, so the same feature can look completely different in different apps. Take a timer:

- Timing one thing that users start right after opening: an **action stage**, with the readout centered and the start button as the focal point.
- Running several timers at once: a **collection**, one row per timer with remaining time in the trailing value and "new" in the top bar.
- Caring about focus time across the week: **readouts and status**, with this week's total as the primary readout and a bar chart by day below it.

Answer the three questions in the first section to find the type, then pick the layout. Do not pick an attractive layout first and squeeze the content into it.
