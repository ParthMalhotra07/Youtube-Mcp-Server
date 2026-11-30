# QuotaTracker

Source: [`QuotaTracker.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/QuotaTracker.java)  
Kind: class

## What it does

Local daily quota budget. It only counts calls made by this server, not other users of the same Google project, so it is a safeguard in front of Google's own limit, not a replacement for it. The day rolls over at midnight Pacific time, when Google resets quota (to confirm).

## Members

- `public synchronized void ensureAvailable(int units)`: Rejects the work if the budget cannot cover it.
- `public synchronized void charge(int units)`: Records the quota a call is about to use, or rejects it if the budget cannot cover it.
