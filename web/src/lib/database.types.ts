// Hand-written to match supabase/migrations/*.sql until a project is linked.
// Once it is, replace this file with:
//   supabase gen types typescript --project-id <id> > web/src/lib/database.types.ts
// Shape follows the generator's output so the swap is drop-in.

export type Json = string | number | boolean | null | { [key: string]: Json | undefined } | Json[];

type SlotCategory = "events" | "promo" | "tuition" | "remote";
type SlotStatus = "draft" | "open" | "full" | "locked" | "completed" | "cancelled";
type BookingMode = "instant" | "approve";
type BookingPolicy = "anyone_verified" | "women_only" | "saved_only";
type ApplicationStatus =
  | "applied"
  | "confirmed"
  | "waitlisted"
  | "declined"
  | "withdrawn"
  | "late_cancel"
  | "completed"
  | "no_show";
type PaymentStatus = "unpaid" | "paid_upi" | "paid_cash";
type PostKind = "story" | "tip" | "shoutout" | "question";
type ExploreScope = "nearby" | "city" | "remote";

type ApplicationRow = {
  id: string;
  slot_id: string;
  applicant_id: string;
  status: ApplicationStatus;
  seat_no: number | null;
  waitlist_pos: number | null;
  note: string | null;
  payment_status: PaymentStatus;
  completed_at: string | null;
  created_at: string;
  updated_at: string;
};

type SlotRow = {
  id: string;
  poster_id: string;
  title: string;
  description: string | null;
  category: SlotCategory;
  starts_at: string;
  ends_at: string;
  is_remote: boolean;
  /** Not selectable by clients (column grant). Use slot_details. */
  location: unknown;
  /** Not selectable by clients (column grant). Use slot_details. */
  address_text: string | null;
  area_text: string | null;
  city: string | null;
  /** Not selectable by clients (column grant). Use slot_details. */
  report_note: string | null;
  pay_per_person: number;
  seats: number;
  booking_mode: BookingMode;
  policy: BookingPolicy;
  status: SlotStatus;
  boosted_until: string | null;
  created_at: string;
  updated_at: string;
};

type ReviewRow = {
  id: string;
  slot_id: string;
  author_id: string;
  subject_id: string;
  rating: number;
  body: string | null;
  created_at: string;
};

export type Database = {
  public: {
    Tables: {
      profiles: {
        Row: {
          id: string;
          display_name: string;
          is_business: boolean;
          business_name: string | null;
          bio: string | null;
          avatar_path: string | null;
          home_area: string | null;
          city: string | null;
          skills: string[];
          languages: string[];
          id_verified: boolean;
          created_at: string;
          updated_at: string;
        };
        Insert: never;
        Update: {
          display_name?: string;
          business_name?: string | null;
          bio?: string | null;
          avatar_path?: string | null;
          home_area?: string | null;
          city?: string | null;
          skills?: string[];
          languages?: string[];
        };
        Relationships: [];
      };
      profile_private: {
        Row: {
          user_id: string;
          gender: "female" | "male" | "nonbinary" | "undisclosed" | null;
          home_location: unknown;
          emergency_contact_name: string | null;
          emergency_contact_phone: string | null;
          updated_at: string;
        };
        Insert: never;
        Update: {
          gender?: "female" | "male" | "nonbinary" | "undisclosed" | null;
          home_location?: unknown;
          emergency_contact_name?: string | null;
          emergency_contact_phone?: string | null;
        };
        Relationships: [];
      };
      preferences: {
        Row: {
          user_id: string;
          scope: ExploreScope;
          radius_km: number;
          categories: SlotCategory[];
          availability: string;
          min_pay: number;
          women_safe_first: boolean;
          onboarded_at: string | null;
          include_remote: boolean;
          city: string | null;
          updated_at: string;
        };
        Insert: never;
        Update: {
          scope?: ExploreScope;
          radius_km?: number;
          categories?: SlotCategory[];
          availability?: string;
          min_pay?: number;
          women_safe_first?: boolean;
          onboarded_at?: string | null;
          include_remote?: boolean;
          city?: string | null;
        };
        Relationships: [];
      };
      slots: {
        Row: SlotRow;
        Insert: never;
        Update: { title?: string; description?: string | null; report_note?: string | null };
        Relationships: [
          {
            foreignKeyName: "slots_poster_id_fkey";
            columns: ["poster_id"];
            isOneToOne: false;
            referencedRelation: "profiles";
            referencedColumns: ["id"];
          },
        ];
      };
      applications: {
        Row: ApplicationRow;
        Insert: never;
        Update: never;
        Relationships: [
          {
            foreignKeyName: "applications_slot_id_fkey";
            columns: ["slot_id"];
            isOneToOne: false;
            referencedRelation: "slots";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "applications_applicant_id_fkey";
            columns: ["applicant_id"];
            isOneToOne: false;
            referencedRelation: "profiles";
            referencedColumns: ["id"];
          },
        ];
      };
      reviews: {
        Row: ReviewRow;
        Insert: never;
        Update: never;
        Relationships: [
          {
            foreignKeyName: "reviews_slot_id_fkey";
            columns: ["slot_id"];
            isOneToOne: false;
            referencedRelation: "slots";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "reviews_author_id_fkey";
            columns: ["author_id"];
            isOneToOne: false;
            referencedRelation: "profiles";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "reviews_subject_id_fkey";
            columns: ["subject_id"];
            isOneToOne: false;
            referencedRelation: "profiles";
            referencedColumns: ["id"];
          },
        ];
      };
      saved_workers: {
        Row: { poster_id: string; worker_id: string; created_at: string };
        Insert: { poster_id: string; worker_id: string };
        Update: never;
        Relationships: [
          {
            foreignKeyName: "saved_workers_poster_id_fkey";
            columns: ["poster_id"];
            isOneToOne: false;
            referencedRelation: "profiles";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "saved_workers_worker_id_fkey";
            columns: ["worker_id"];
            isOneToOne: false;
            referencedRelation: "profiles";
            referencedColumns: ["id"];
          },
        ];
      };
      community_posts: {
        Row: {
          id: string;
          author_id: string;
          kind: PostKind;
          title: string;
          body: string | null;
          linked_slot_id: string | null;
          city: string | null;
          area_text: string | null;
          created_at: string;
          updated_at: string;
        };
        Insert: {
          author_id: string;
          kind: PostKind;
          title: string;
          body?: string | null;
          linked_slot_id?: string | null;
          city?: string | null;
          area_text?: string | null;
        };
        Update: { title?: string; body?: string | null };
        Relationships: [
          {
            foreignKeyName: "community_posts_author_id_fkey";
            columns: ["author_id"];
            isOneToOne: false;
            referencedRelation: "profiles";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "community_posts_linked_slot_id_fkey";
            columns: ["linked_slot_id"];
            isOneToOne: false;
            referencedRelation: "slots";
            referencedColumns: ["id"];
          },
        ];
      };
      post_likes: {
        Row: { post_id: string; user_id: string; created_at: string };
        Insert: { post_id: string; user_id: string };
        Update: never;
        Relationships: [
          {
            foreignKeyName: "post_likes_post_id_fkey";
            columns: ["post_id"];
            isOneToOne: false;
            referencedRelation: "community_posts";
            referencedColumns: ["id"];
          },
        ];
      };
      post_replies: {
        Row: { id: string; post_id: string; author_id: string; body: string; created_at: string };
        Insert: { post_id: string; author_id: string; body: string };
        Update: never;
        Relationships: [
          {
            foreignKeyName: "post_replies_post_id_fkey";
            columns: ["post_id"];
            isOneToOne: false;
            referencedRelation: "community_posts";
            referencedColumns: ["id"];
          },
          {
            foreignKeyName: "post_replies_author_id_fkey";
            columns: ["author_id"];
            isOneToOne: false;
            referencedRelation: "profiles";
            referencedColumns: ["id"];
          },
        ];
      };
      notifications: {
        Row: {
          id: string;
          user_id: string;
          kind:
            | "booking_confirmed"
            | "application_received"
            | "application_confirmed"
            | "application_declined"
            | "waitlist_promoted"
            | "slot_reminder"
            | "slot_cancelled"
            | "slot_completed"
            | "review_received";
          slot_id: string | null;
          payload: Json;
          read_at: string | null;
          emailed_at: string | null;
          created_at: string;
        };
        Insert: never;
        Update: { read_at?: string | null };
        Relationships: [
          {
            foreignKeyName: "notifications_slot_id_fkey";
            columns: ["slot_id"];
            isOneToOne: false;
            referencedRelation: "slots";
            referencedColumns: ["id"];
          },
        ];
      };
      messages: {
        Row: { id: string; application_id: string; sender_id: string; body: string; created_at: string };
        Insert: never;
        Update: never;
        Relationships: [];
      };
    };
    Views: { [_ in never]: never };
    Functions: {
      slots_nearby: {
        Args: {
          p_lat?: number | null;
          p_lng?: number | null;
          p_scope?: ExploreScope;
          p_radius_km?: number;
          p_city?: string | null;
          p_from?: string;
          p_to?: string;
          p_categories?: SlotCategory[] | null;
          p_min_pay?: number;
          p_limit?: number;
          p_offset?: number;
          p_include_remote?: boolean;
        };
        Returns: {
          id: string;
          poster_id: string;
          poster_name: string;
          poster_is_business: boolean;
          poster_verified: boolean;
          title: string;
          category: SlotCategory;
          starts_at: string;
          ends_at: string;
          is_remote: boolean;
          area_text: string | null;
          city: string | null;
          pay_per_person: number;
          seats: number;
          seats_taken: number;
          booking_mode: BookingMode;
          policy: BookingPolicy;
          status: SlotStatus;
          distance_m: number | null;
          boosted: boolean;
        }[];
      };
      slot_details: { Args: { p_slot_id: string }; Returns: Json };
      create_slot: {
        Args: {
          p_title: string;
          p_category: SlotCategory;
          p_starts_at: string;
          p_ends_at: string;
          p_pay_per_person: number;
          p_seats: number;
          p_is_remote?: boolean;
          p_lat?: number | null;
          p_lng?: number | null;
          p_address_text?: string | null;
          p_area_text?: string | null;
          p_city?: string | null;
          p_description?: string | null;
          p_report_note?: string | null;
          p_booking_mode?: BookingMode;
          p_policy?: BookingPolicy;
          p_publish?: boolean;
        };
        Returns: SlotRow;
      };
      cancel_slot: { Args: { p_slot_id: string }; Returns: undefined };
      book_slot: { Args: { p_slot_id: string; p_note?: string | null }; Returns: ApplicationRow };
      withdraw_application: { Args: { p_application_id: string }; Returns: ApplicationRow };
      confirm_applicant: { Args: { p_application_id: string }; Returns: ApplicationRow };
      decline_applicant: { Args: { p_application_id: string }; Returns: ApplicationRow };
      mark_attendance: {
        Args: { p_application_id: string; p_attended: boolean; p_payment?: PaymentStatus };
        Returns: ApplicationRow;
      };
      leave_review: {
        Args: { p_slot_id: string; p_subject_id: string; p_rating: number; p_body?: string | null };
        Returns: ReviewRow;
      };
      profile_stats: {
        Args: { p_user_id: string };
        Returns: {
          slots_done: number;
          no_shows: number;
          late_cancels: number;
          show_up_rate: number | null;
          rating_avg: number | null;
          rating_count: number;
          slots_posted: number;
        }[];
      };
      my_earnings: {
        Args: { p_from: string; p_to: string };
        Returns: { earned: number; earned_slots: number; awaiting: number; paid_out: number; expected: number }[];
      };
      send_message: {
        Args: { p_application_id: string; p_body: string };
        Returns: { id: string; application_id: string; sender_id: string; body: string; created_at: string };
      };
      mark_thread_read: { Args: { p_application_id: string }; Returns: undefined };
      unread_message_count: { Args: Record<PropertyKey, never>; Returns: number };
      my_threads: {
        Args: Record<PropertyKey, never>;
        Returns: {
          application_id: string;
          slot_id: string;
          slot_title: string;
          slot_starts_at: string;
          status: "applied" | "confirmed" | "waitlisted" | "declined" | "withdrawn" | "late_cancel" | "completed" | "no_show";
          other_id: string;
          other_name: string;
          other_is_business: boolean;
          other_avatar: string | null;
          last_body: string | null;
          last_at: string | null;
          last_sender_id: string | null;
          unread: number;
          i_am_poster: boolean;
        }[];
      };
      my_slot_counts: {
        Args: Record<PropertyKey, never>;
        Returns: { applied_upcoming: number; posted_upcoming: number; new_applicants: number; is_business: boolean | null }[];
      };
    };
    Enums: {
      slot_category: SlotCategory;
      slot_status: SlotStatus;
      booking_mode: BookingMode;
      booking_policy: BookingPolicy;
      application_status: ApplicationStatus;
      payment_status: PaymentStatus;
      post_kind: PostKind;
      explore_scope: ExploreScope;
    };
    CompositeTypes: { [_ in never]: never };
  };
};

type PublicSchema = Database["public"];
export type Tables<T extends keyof PublicSchema["Tables"]> = PublicSchema["Tables"][T]["Row"];
export type Enums<T extends keyof PublicSchema["Enums"]> = PublicSchema["Enums"][T];
export type RpcReturns<T extends keyof PublicSchema["Functions"]> = PublicSchema["Functions"][T]["Returns"];

/** Shape of the jsonb returned by slot_details(). */
export type SlotDetails = {
  id: string;
  poster_id: string;
  title: string;
  description: string | null;
  category: SlotCategory;
  starts_at: string;
  ends_at: string;
  is_remote: boolean;
  area_text: string | null;
  city: string | null;
  pay_per_person: number;
  seats: number;
  seats_taken: number;
  booking_mode: BookingMode;
  policy: BookingPolicy;
  status: SlotStatus;
  my_application: Omit<ApplicationRow, "note"> | null;
  is_mine: boolean;
  poster: {
    id: string;
    display_name: string;
    is_business: boolean;
    id_verified: boolean;
    avatar_path: string | null;
  } | null;
  // Only for the poster and confirmed people:
  address_text?: string | null;
  report_note?: string | null;
  lat?: number | null;
  lng?: number | null;
};

export type NearbySlot = RpcReturns<"slots_nearby">[number];
