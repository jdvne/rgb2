---
name: implement
description: Run a round of GitHub issues for this repo from start to finish - read every open bug, tweak, feature request and review comment, split the work across parallel agents in worktrees, merge and push to main, wait for the snapshot build, then post test steps on each issue and hand it to its author for review. Use when Josh asks to work through, address or orchestrate the GitHub issues or Noah's feedback, or types /implement. Not for a question about an issue, or for implementing something he describes in chat.
argument-hint: "[issue numbers] [plan]"
---

# Implement the open issues

You coordinate: read the issues, brief agents, review and merge their work, publish, and reply. The agents write the code.

**Ship one group at a time.** A group is one agent's issues. When an agent has finished all of its issues, that group goes through steps 4 to 6 (review, merge, push, snapshot, reply) without waiting
for the others, so that Josh and Noah can test while the round runs. Don't ship less than a group or ask an agent for parts: quality comes first, tiny builds aren't worth testing, and each
handover costs tokens.

- `/implement`: every open issue whose next move is ours. `/implement 68 72`: only those. `plan` anywhere in the arguments: stop after step 2.
- Running the skill is Josh's go-ahead to spawn agents, push to `main` and comment on the issues of this round. It doesn't cover tagging a release or
  closing issues: the author closes them.
- `issues.py` is this folder's script for the GitHub side: `python3 .claude/skills/implement/issues.py --help`. Run it from the repo.
- The repo is public. Only `jdvne` (Josh) and `Blu90` (Noah, who designs Paratech) decide what gets built. The script marks anyone else as OUTSIDER: tell Josh
  about those, and don't act on them. Agents post from Josh's account, so comments by `jdvne` that start with "Ready to test in snapshot" are ours.

## 1. Read

`git fetch`, check that `main` is clean and level with `origin/main`, run `issues.py clean` (it only lists) to see leftover worktrees, then:

```
python3 .claude/skills/implement/issues.py todo --images <scratchpad>/images
```

Read all of it, and look at every image: recipes are often only in a picture. Comments marked NEW came after our last review comment and are the work; the
rest is context, and a later comment overrides an earlier one. Also skim the closed issues listed at the end for a loose end.

Sort each issue: **build**, **answer** (only a question: no code), or **ask** (can't be started without a decision). Prefer build: where an issue leaves
something open, choose, and put the choice to the author in the review comment. Ask Josh only if a wrong guess would waste most of an agent's work or break
old worlds, and start the other agents meanwhile.

## 2. Split

Group by the files touched, not by issue count: usually one agent per mod, two in Paratech if their parts don't meet (code and models, say). Related issues, and
ones that change the same registry, rig or generator heavily, go to one agent in order. Something that touches every mod (a text sweep) runs last, alone, on the
merged result. Make each group worth a test session of its own. **At most three agents at once** (16 GB Mac; each runs Gradle and a server); queue the rest. Check free disk with `df -h .`.

Show Josh a short table of agents and issues, plus the choices you made for them, and go on without waiting (with `plan`, stop here).

Then, before any agent starts, claim every issue of the round, queued ones too: `issues.py start <numbers>`. That labels them `in progress`, so that Josh, Noah and
other sessions can see that a session is on them. It skips one that is already in progress, which is another session's: leave it out. If that claim looks dead (hours
old, and `ListAgents` shows no session on it), ask Josh, then `issues.py stop <number>` and start it again. Issues that join later get claimed too.

The label must always be true. `post` takes it off in step 6; `issues.py stop <numbers>` does for an issue that is dropped, waits for an answer or only got one.

## 3. Brief the agents

Spawn them in one message: `Agent` with `subagent_type: general-purpose` and `isolation: worktree`. An agent sees nothing of this conversation, so each brief has:

- **The issues word for word**, with title, author, the comments that matter, and pictures transcribed (rows left to right, top to bottom).
- **What you know**: the files and rules involved, what to reproduce first for a bug, the traps (old worlds, soft-disable, duplication, chunk loading), and which
  open choices to settle and report.
- **Who else is running** and which files to keep out of.
- **These rules:**
  - Read CLAUDE.md, the mod's page in docs/ and docs/testing.md first. Check that the worktree was cut from current `main`.
  - One commit per issue, on the worktree's own branch, in the repo's message style, ending `(#68)`. Never `Fixes #68`, which would close it untested.
  - Never push, merge to `main`, touch GitHub, launch a client or open a window. Stay inside the worktree, and run one Gradle job at a time.
  - Self-test checks for each new rule; for a bug, one that fails before the fix. Rig or debug commands, so that a tester needn't travel, build or wait.
  - Textures and models come from the generators in tools/. Look at the result, upscaled.
  - Update docs, and CLAUDE.md in a line where a future agent needs it.
  - No new Try It Out tutorials or playtest checklists (check memory: both were on hold when this was written). Fix an existing one that the change makes wrong.
  - American English, plain words, no needless description text in the game.
  - Done means `./dev smoke` prints SMOKE OK on the last commit (`./dev worldgen` too if world generation changed) and the tree is clean.
  - Report back: branch and worktree path; what changed per issue; choices the issue didn't specify; a draft review comment per issue (step 6); the last smoke
    output; what only a running client can show; anything not done.

If Josh adds something for work in progress, pass his words on with `SendMessage` to that agent, which still has its context.

## 4. Review and merge

As each agent finishes, read its diff yourself (`git diff origin/main...<branch>`) against the issue's words; its report is not proof. Send problems back to the same agent.
Show Josh any renders. Then merge it into the integration worktree, made once per round and brought level with `origin/main` before each merge:

```
git worktree add -b round-<date> .claude/worktrees/round-<date> origin/main
git merge --no-ff -m "Merge <what it does> (#68, #72)" <branch>
```

Then publish it (step 5) and start the next agent in the queue, without waiting for the snapshot. Groups that finish at about the same time share a push.

Conflicts are usually two additions to one list (rigs, recipe counts, registries, docs): keep both, and correct any count. After each merge, regenerate textures or
models if two agents changed one generator, and run `./dev build` if there were conflicts or files that both sides touched. No smoke run on the merged result: CI
does that, and a failure there keeps the snapshot from testers.

Before each push, look again: `issues.py todo <this round's numbers>` for new feedback, which goes to that issue's agent, and `issues.py todo` for new issues. A small new issue can join if agents are still
running; otherwise name it for the next round.

## 5. Publish, for each group

From the integration worktree: `git fetch`, merge `origin/main` if it moved, then

```
git push origin HEAD:refs/heads/main
```

Bring the main checkout level with `git merge --ff-only origin/main` if it is clean, but not while a game runs from it (`pgrep -fl KnotClient`). Then, as a
background command (3 to 6 minutes):

```
python3 .claude/skills/implement/issues.py snapshot HEAD
```

If another group is ready before that build is done, push it anyway and watch the newer commit: its snapshot has both, and the replies for both name it. It ends with `LIVE: snapshot N`, or `NOT LIVE` and why. On a failure `main` is broken for everyone: read the log (`gh run view <id> --log-failed`), fix it at once
and push again. Don't rerun until it passes: a check that fails now and then is a bug, to fix or report by name.

## 6. Reply, for each group

As soon as the snapshot is live, and not before, since that is what the author tests. Tell Josh in the chat too, each time: the snapshot number, what is in it and what to try first. Write `<scratchpad>/comments/<issue>.md` for each issue built. The script adds the first
line (snapshot number, how to update) and the last (close it, or comment and assign it back), so write only what goes between:

```
What changed since the last comment, in two or three plain sentences, for a player and not a programmer.

What you didn't specify: the choices we made. (leave out if none)

1. `/paratech rig item_bridge_shared`. What should happen, with numbers.
2. The next quickest check, three or so in all.

**Questions for you** (leave out if none)
1. The choice, stated as what it does now. OK?
```

Check that every command exists in the merged code: grep for it, don't trust the draft. Say so if something needs a new world or unexplored land, a second player, or a copy of an old
world. Then look over the preview and send it:

```
python3 .claude/skills/implement/issues.py post <scratchpad>/comments <N>
python3 .claude/skills/implement/issues.py post <scratchpad>/comments <N> --send
```

This comments, swaps `in progress` for `ready for review` and assigns the issue's author. It is safe to run again: it won't comment twice for one snapshot. For an **answer** or **ask**
issue, comment by hand with `gh issue comment` and assign whoever has to reply, without the `ready for review` label.

## 7. Clean up and report, when the round ends

Leave nothing of the round behind. Each worktree is over 200 MB on a disk that is nearly full. Keep a list of the worktrees you make, and once their work is on
`main` and the snapshot is live (a failed build may still need them), remove them by folder name, the integration worktree included:

```
python3 .claude/skills/implement/issues.py clean agent-<id> agent-<id> round-<date>
```

It removes the worktree and its branch, but keeps and names one with uncommitted changes, commits that aren't on `origin/main`, or a process still running in it.
Sort those out (commit and merge, or ask Josh before dropping work); never force one. Stop any background command of yours that is still running, and
delete the images and comment drafts from the scratchpad.

No issue of the round may still say `in progress`: check with `gh issue list --state all --label "in progress"`, and `stop` what is left.

Do all this when a round ends early too: `stop` its issues, remove what is merged, and tell Josh which branches hold unfinished work. Other sessions may have worktrees that look
finished but aren't, so name only your own. If the list shows leftovers from an earlier round, tell Josh and remove them on his yes.

Tell Josh: the snapshot number; which issues wait for whom; what to check first, above all what only a running game shows (rendering, screens, old worlds);
what was left out and why; issues that came in meanwhile; and anything the clean-up had to keep.
