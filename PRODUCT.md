# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

(A mobile app is planned later. Current mockups show both the responsive web app and the future phone app as HTML.)

## Stack

Static HTML/CSS mockups for now, at the user's request: they are meant for tweaking before real design and development begin. The production stack is undecided.

## Users

One unified account type. Any person can both apply to slots and post slots, so there is no separate "worker app" and "employer app" (unlike Naukri or LinkedIn). The only exception is a sign-up option, "I'm a business", for businesses that will only ever post. Those accounts never see apply flows.

The two roles a person can play:

- **Doers (workers):** students, working professionals with free weekends, homemakers and freelancers. They have spare time slots, such as Saturdays, Sundays or weekday evenings after 6, and want quick, trustworthy, flexible earnings.
- **Posters:** shops, event organizers, small startups, local businesses and parents looking for tuition. They need someone for "just this Sunday" or a 3-hour slot, fast and without a hiring process.

## Product Purpose

A marketplace for short, time-bound work: weekend jobs and specific time-slot jobs. Work can be on-ground and local (waiters, event helpers, pamphlet distribution, promoters, delivery help, home tuition) or remote and skilled (writing, design, video editing, app testing, data entry, support shifts). Success means a poster fills a slot with someone who actually shows up, and a doer turns free hours into paid work without back-and-forth.

## Positioning

- **The time slot is the unit of work, not the job.** A posting reads like "Sat 10am–2pm · ₹600 · Pamphlet distribution · Station Road".
- **A doer's profile is an availability calendar.**
- **Discovery works like a dating app.** Users set preferences once: radius (within X km, within city, or global/remote), work type, gender preference where relevant, and slot times. The app then suggests matching gigs and matching people.
- **Booking is instant**, like booking a cab.
- **Reliability is measured by show-up rate**, not just star ratings.

## Operating Context

- India-first: ₹ currency, Indian cities and localities, UPI payouts.
- WhatsApp is the main notification channel.
- Launch in one city.

## Capabilities and Constraints

App structure (confirmed):
- **Tabs:** Explore, My slots, Post (a centre action), Community and Profile. Earnings live inside Profile.
- **First open:** sign up or log in, then preferences. Signing in can be skipped to browse Explore as a guest.
- **Guest gate:** applying, booking or posting sends a guest to sign in first, and returns them to what they were doing afterwards.
- **My slots:** holds both the slots you applied to and the slots you posted, with their applicants. A user who has both sees a toggle between Applied and Posted. Business accounts see Posted only.
- **Community:** stories from people and businesses (experiences, success stories), tips, shout-outs and questions. A post can link to a live slot.

MVP:
- Posters create a slot with time, location (or remote), pay and category.
- Doers have a profile with skills, availability and area.
- Preference setup: radius, type, gender and slot times. A feed of suggestions follows from it.
- Doers apply or book instantly, and the poster confirms.
- Either side marks the job complete, and both rate each other.
- The reliability score is based on show-up rate.
- Notifications go out via WhatsApp.

Deliberately deferred:
- In-app payments and escrow. Parties settle pay directly at first.

Planned revenue (not shown as live features):
- A commission per completed job.
- Paid urgent or featured postings.
- A monthly plan for frequent posters.

Trust and safety:
- Basic ID verification.
- Extra care for home tuition and for women workers.

## Brand Commitments

The product has no name yet. Use a working placeholder. All copy is in English.

## Evidence on Hand

None. There are no real users, testimonials, metrics or partners yet. All demonstration data in mockups is synthetic, and claims of traction must not be invented.

## Product Principles

1. **Time first.** Every screen answers "when, where, how much" before anything else.
2. **Two-sided parity.** The doer and poster experiences are equally first-class.
3. **Trust is visible.** Verification and show-up rate are shown where the decision happens.
4. **Zero back-and-forth.** Book, confirm and done, with WhatsApp for updates.
5. **Preferences, not search.** The user sets radius and type once, and the app does the matching.

## Accessibility & Inclusion

- Safety features for women workers.
- Choosing a gender preference must feel like safety and comfort, not discrimination.
- Mobile-first users on mid-range Android phones.
