import SwiftUI

@MainActor @Observable
final class CommunityModel {
    var posts: [CommunityPost] = []
    var liked: Set<UUID> = []
    var likeDelta: [UUID: Int] = [:]
    var authorStats: [UUID: ProfileStats] = [:]
    var filter: PostKind?
    var loading = false
    var error: String?

    func load(app: AppModel) async {
        guard let service = app.service else { return }
        loading = true; error = nil
        defer { loading = false }
        do {
            posts = try await service.communityPosts(kind: filter)
            liked = (try? await service.myLikedPostIDs()) ?? []
            likeDelta = [:]
            let ids = Set(posts.map(\.authorId)).subtracting(authorStats.keys)
            await withTaskGroup(of: (UUID, ProfileStats?).self) { g in
                for id in ids { g.addTask { (id, try? await service.profileStats(id)) } }
                for await (id, s) in g { if let s { authorStats[id] = s } }
            }
        } catch { self.error = AppError.from(error).message }
    }
}

/// Screen 7: stories, tips, shout-outs and questions. A post can link the author's own slot, with Book.
struct CommunityScreen: View {
    @Environment(AppModel.self) private var app
    @State private var model = CommunityModel()
    @State private var openPost: CommunityPost?
    var preloaded: CommunityModel?

    private var m: CommunityModel { preloaded ?? model }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                HStack {
                    Text("Community").font(Typeface.hind(22, .bold, relativeTo: .title2)).accessibilityAddTraits(.isHeader)
                    Spacer()
                    Button {
                        if app.requireSignIn(for: .write) { app.showCommunityComposer = true }
                    } label: { Label("Write", systemImage: "plus").labelStyle(TightLabel(spacing: 6)) }
                    .buttonStyle(.primarySmall)
                }
                .foregroundStyle(SpareBirdsColor.ink)
                .padding(.horizontal, 20).padding(.top, 6).padding(.bottom, 8)

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 6) {
                        Chip(title: "Everything", selected: m.filter == nil, compact: true) { setFilter(nil) }
                        ForEach(PostKind.allCases) { k in
                            Chip(title: k.plural, dot: k.tint.dot, selected: m.filter == k, compact: true) { setFilter(k) }
                        }
                    }
                    .padding(.horizontal, 20)
                }
                .padding(.bottom, 4)

                if !app.isConfigured && preloaded == nil {
                    VStack { BackendNotConfigured(); Spacer() }.padding(20)
                } else {
                    ScrollView {
                        LazyVStack(spacing: 12) {
                            if let e = m.error { Notice(icon: "exclamationmark.triangle", text: e, info: false) }
                            if m.posts.isEmpty && !m.loading {
                                EmptyState(icon: "bubble.left.and.bubble.right", title: "Nothing here yet",
                                           message: "Share how a slot went, a tip, or ask the community.")
                            }
                            ForEach(m.posts) { p in
                                PostCard(post: p, stats: m.authorStats[p.authorId], liked: m.liked.contains(p.id),
                                         likeCount: p.likeCount + (m.likeDelta[p.id] ?? 0),
                                         onLike: { toggleLike(p) }, onOpen: { openPost = p })
                            }
                        }
                        .padding(.horizontal, 20).padding(.vertical, 8)
                    }
                    .refreshable { await model.load(app: app) }
                }
            }
            .background(SpareBirdsColor.ground.ignoresSafeArea())
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(item: $openPost) { PostDetailScreen(post: $0) }
            .navigationDestination(for: UUID.self) { SlotDetailScreen(slotID: $0) }
        }
        .task(id: app.dataVersion) { if preloaded == nil { await model.load(app: app) } }
        .sheet(isPresented: Binding(get: { app.showCommunityComposer }, set: { app.showCommunityComposer = $0 })) {
            ComposePostSheet()
        }
    }

    private func setFilter(_ k: PostKind?) {
        m.filter = k
        if preloaded == nil { Task { await model.load(app: app) } }
    }

    private func toggleLike(_ p: CommunityPost) {
        guard app.requireSignIn(for: .like(p.id)), let service = app.service else { return }
        let on = !m.liked.contains(p.id)
        let m = self.m
        func apply(_ v: Bool) {
            if v { m.liked.insert(p.id) } else { m.liked.remove(p.id) }
            m.likeDelta[p.id, default: 0] += v ? 1 : -1
        }
        apply(on)
        Task {
            do { try await service.setLike(postID: p.id, liked: on) }
            catch { apply(!on); app.handle(error, retry: .like(p.id)) }
        }
    }
}

struct PostCard: View {
    let post: CommunityPost
    let stats: ProfileStats?
    let liked: Bool
    let likeCount: Int
    var onLike: () -> Void
    var onOpen: () -> Void
    @Environment(AppModel.self) private var app

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 10) {
                Avatar(name: post.author?.displayName ?? "?", square: post.author?.isBusiness ?? false, size: 30)
                VStack(alignment: .leading, spacing: 0) {
                    Text(post.author?.displayName ?? "Member").font(Typeface.hind(14.5, .bold))
                    Text(authorLine).font(Typeface.hind(12.5)).foregroundStyle(SpareBirdsColor.ink3)
                }
                Spacer()
                KindPill(kind: post.kind)
            }
            Text(post.title).font(Typeface.hind(17, .bold, relativeTo: .headline)).foregroundStyle(SpareBirdsColor.ink)
                .padding(.top, 10).padding(.bottom, 4)
            if let b = post.body, !b.isEmpty {
                Text(b).font(Typeface.hind(14.5)).foregroundStyle(SpareBirdsColor.ink2).lineLimit(3)
            }
            if let s = post.linkedSlot { linked(s) }
            HStack(spacing: 16) {
                Button(action: onLike) {
                    Label("\(likeCount)", systemImage: liked ? "heart.fill" : "heart")
                        .labelStyle(TightLabel(spacing: 5))
                        .foregroundStyle(liked ? SpareBirdsColor.bad : SpareBirdsColor.ink3)
                        .minTouchTarget()
                }
                .accessibilityLabel(liked ? "Unlike" : "Like")
                .accessibilityValue("\(likeCount) likes")
                Button(action: onOpen) {
                    Label(post.replyCount == 0 ? "Reply" : "\(post.replyCount) \(post.replyCount == 1 ? "reply" : "replies")",
                          systemImage: "arrowshape.turn.up.left")
                        .labelStyle(TightLabel(spacing: 5)).minTouchTarget()
                }
                Spacer()
            }
            .font(Typeface.hind(13, .semibold)).foregroundStyle(SpareBirdsColor.ink3)
            .buttonStyle(.plain)
            .padding(.top, 2)
        }
        .padding(14)
        .background(SpareBirdsColor.surface, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .cardShadow()
        .contentShape(Rectangle())
        .onTapGesture(perform: onOpen)
    }

    private var authorLine: String {
        guard let a = post.author else { return "" }
        if a.isBusiness { return ["Business", a.homeArea].compactMap { $0 }.joined(separator: " · ") }
        if let s = stats, s.slotsDone > 0 {
            return "\(s.slotsDone) slots\(s.showUpRate.map { " · \(Int($0))% show-up" } ?? "")"
        }
        return a.homeArea ?? "Member"
    }

    private func linked(_ s: CommunityPost.LinkedSlot) -> some View {
        HStack(spacing: 10) {
            Board(text: Fmt.board(s.startsAt, s.endsAt), category: s.category, style: .sm, spoken: Fmt.spokenRange(s.startsAt, s.endsAt))
            VStack(alignment: .leading, spacing: 0) {
                Text("\(s.title) · \(Fmt.rupees(s.payPerPerson))").font(Typeface.hind(14, .bold)).lineLimit(2)
                Text(s.status == .full ? "Full, join the waitlist" : "\(s.seats) spot\(s.seats == 1 ? "" : "s")")
                    .font(Typeface.hind(12.5)).foregroundStyle(SpareBirdsColor.ink3)
            }
            Spacer(minLength: 0)
            if !app.isBusiness && (s.status == .open || s.status == .full) {
                Button("Book") {
                    Task {
                        await app.book(SlotContext(id: s.id, title: s.title, category: s.category, startsAt: s.startsAt,
                                                   endsAt: s.endsAt, posterName: post.author?.displayName ?? "", pay: s.payPerPerson))
                    }
                }
                .buttonStyle(.primarySmall)
                .accessibilityLabel("Book \(s.title)")
            }
        }
        .padding(10)
        .overlay(RoundedRectangle(cornerRadius: 10).strokeBorder(SpareBirdsColor.line))
        .padding(.top, 10)
    }
}

extension SlotContext {
    init(id: UUID, title: String, category: SlotCategory, startsAt: Date, endsAt: Date, posterName: String, pay: Int) {
        self.id = id; self.title = title; self.category = category; self.startsAt = startsAt; self.endsAt = endsAt
        self.posterName = posterName; self.pay = pay
    }
}

struct KindPill: View {
    let kind: PostKind
    var body: some View {
        Text(kind.label.uppercased())
            .font(Typeface.hind(12, .bold, relativeTo: .caption)).tracking(0.5)
            .padding(.horizontal, 10).padding(.vertical, 4)
            .foregroundStyle(kind.tint.fg).background(kind.tint.bg, in: Capsule())
            .fixedSize()
    }
}

struct PostDetailScreen: View {
    let post: CommunityPost
    @Environment(AppModel.self) private var app
    @State private var replies: [PostReply] = []
    @State private var draft = ""
    @State private var sending = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                HStack { KindPill(kind: post.kind); Spacer() }
                Text(post.title).font(Typeface.title).foregroundStyle(SpareBirdsColor.ink)
                if let b = post.body { Text(b).font(Typeface.body).foregroundStyle(SpareBirdsColor.ink2) }
                SectionLabel(text: "Replies").padding(.top, 10)
                if replies.isEmpty { Text("No replies yet.").font(Typeface.hind(14)).foregroundStyle(SpareBirdsColor.ink3) }
                ForEach(replies) { r in
                    HStack(alignment: .top, spacing: 10) {
                        Avatar(name: r.author?.displayName ?? "?", square: r.author?.isBusiness ?? false, size: 28)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(r.author?.displayName ?? "Member").font(Typeface.hind(14, .bold))
                            Text(r.body).font(Typeface.hind(14.5)).foregroundStyle(SpareBirdsColor.ink2)
                        }
                    }
                    .accessibilityElement(children: .combine)
                }
            }
            .padding(20)
        }
        .background(SpareBirdsColor.ground.ignoresSafeArea())
        .navigationTitle(post.kind.label)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar(.visible, for: .navigationBar)
        .safeAreaInset(edge: .bottom) {
            HStack(spacing: 8) {
                TextField("Write a reply", text: $draft, axis: .vertical).lineLimit(1...4).padding(.vertical, 10).inputBox()
                Button("Send") { Task { await send() } }.buttonStyle(.primarySmall)
                    .disabled(draft.trimmingCharacters(in: .whitespaces).isEmpty || sending)
            }
            .padding(.horizontal, 16).padding(.vertical, 8).background(.bar)
        }
        .task { await load() }
    }

    private func load() async { replies = (try? await app.service?.replies(postID: post.id)) ?? [] }

    private func send() async {
        guard app.requireSignIn(for: .reply(post.id)), let service = app.service else { return }
        sending = true
        defer { sending = false }
        do {
            try await service.reply(postID: post.id, body: draft.trimmingCharacters(in: .whitespacesAndNewlines))
            draft = ""
            await load()
        } catch { app.handle(error, retry: .reply(post.id)) }
    }
}

struct ComposePostSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var kind: PostKind = .story
    @State private var title = ""
    @State private var text = ""
    @State private var mySlots: [PostedSlot] = []
    @State private var linked: UUID?
    @State private var error: String?
    @State private var busy = false

    var body: some View {
        NavigationStack {
            Form {
                Section("Kind") {
                    Picker("Kind", selection: $kind) { ForEach(PostKind.allCases) { Text($0.label).tag($0) } }
                        .pickerStyle(.segmented)
                }
                Section("Post") {
                    TextField("Title", text: $title)
                    TextField("Tell people more (optional)", text: $text, axis: .vertical).lineLimit(3...8)
                }
                if !mySlots.isEmpty {
                    Section("Link one of your slots (optional)") {
                        Picker("Slot", selection: $linked) {
                            Text("None").tag(UUID?.none)
                            ForEach(mySlots) { s in Text("\(Fmt.board(s.startsAt, s.endsAt, compact: true)) · \(s.title)").tag(UUID?.some(s.id)) }
                        }
                    }
                }
                if let error { Text(error).foregroundStyle(SpareBirdsColor.bad) }
            }
            .font(Typeface.body)
            .navigationTitle("Write a post")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Post") { Task { await post() } }.disabled(title.trimmingCharacters(in: .whitespaces).count < 4 || busy)
                }
            }
            .task {
                mySlots = ((try? await app.service?.myPostedSlots()) ?? []).filter { $0.status == .open || $0.status == .full }
            }
        }
    }

    private func post() async {
        guard let service = app.service else { error = AppError.notConfigured.message; return }
        busy = true
        defer { busy = false }
        do {
            let body = text.trimmingCharacters(in: .whitespacesAndNewlines)
            try await service.createPost(kind: kind, title: title.trimmingCharacters(in: .whitespaces),
                                         body: body.isEmpty ? nil : body, linkedSlotID: linked)
            app.dataVersion += 1
            dismiss()
        } catch { self.error = AppError.from(error).message }
    }
}
