package app.sparebirds.data

import app.sparebirds.core.AppException
import app.sparebirds.core.ErrorCode
import app.sparebirds.di.Backend
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CommunityRepository @Inject constructor(private val backend: Backend) {

    /** kind: story | tip | shoutout | question, or null for everything. */
    suspend fun posts(kind: String?): List<CommunityPost> = backend.call {
        from("community_posts").select(
            Columns.raw(
                "id,author_id,kind,title,body,created_at,city,area_text," +
                    "author:profiles(id,display_name,is_business,id_verified,home_area)," +
                    "linked:slots(id,title,category,starts_at,ends_at,pay_per_person,seats,status,is_remote,area_text)," +
                    "post_likes(user_id),post_replies(id)"
            )
        ) {
            if (kind != null) filter { eq("kind", kind) }
            order("created_at", Order.DESCENDING)
            limit(50)
        }.decodeList<CommunityPost>()
    }

    suspend fun create(kind: String, title: String, body: String?, linkedSlotId: String?) {
        val uid = backend.uidOrNull() ?: throw AppException(ErrorCode.AUTH_REQUIRED)
        backend.call {
            from("community_posts").insert(buildJsonObject {
                put("author_id", uid)
                put("kind", kind)
                put("title", title)
                body?.takeIf { it.isNotBlank() }?.let { put("body", it) }
                linkedSlotId?.let { put("linked_slot_id", it) }
            })
        }
    }

    suspend fun setLiked(postId: String, liked: Boolean) {
        val uid = backend.uidOrNull() ?: throw AppException(ErrorCode.AUTH_REQUIRED)
        backend.call {
            if (liked) from("post_likes").insert(buildJsonObject { put("post_id", postId); put("user_id", uid) })
            else from("post_likes").delete { filter { eq("post_id", postId); eq("user_id", uid) } }
        }
    }

    suspend fun replies(postId: String): List<Reply> = backend.call {
        from("post_replies").select(Columns.raw("id,body,created_at,author:profiles(id,display_name,is_business)")) {
            filter { eq("post_id", postId) }
            order("created_at", Order.ASCENDING)
        }.decodeList<Reply>()
    }

    suspend fun reply(postId: String, body: String) {
        val uid = backend.uidOrNull() ?: throw AppException(ErrorCode.AUTH_REQUIRED)
        backend.call {
            from("post_replies").insert(buildJsonObject { put("post_id", postId); put("author_id", uid); put("body", body) })
        }
    }
}
