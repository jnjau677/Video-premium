import { pgTable, text, serial, integer, boolean, jsonb } from "drizzle-orm/pg-core";
import { createInsertSchema } from "drizzle-zod";
import { z } from "zod";

// Define media source schema
const mediaSourceSchema = z.object({
  src: z.string().url(),
  type: z.string()
});

// Define subtitle track schema
const subtitleTrackSchema = z.object({
  src: z.string().url(),
  label: z.string(),
  srclang: z.string()
});

// Define the videos table (now supports both video and audio)
export const videos = pgTable("videos", {
  id: serial("id").primaryKey(),
  title: text("title").notNull(),
  description: text("description").notNull(),
  mediaType: text("media_type").notNull().default("video"), // "video" or "audio"
  sources: jsonb("sources").$type<{ src: string; type: string }[]>().notNull(),
  poster: text("poster").notNull(),
  thumbnail: text("thumbnail").notNull(),
  duration: integer("duration").notNull(),
  views: text("views").notNull(),
  likes: text("likes").notNull(),
  dislikes: text("dislikes").notNull(),
  channel: text("channel").notNull(),
  uploadedAgo: text("uploaded_ago").notNull(),
  subtitles: jsonb("subtitles").$type<{ src: string; label: string; srclang: string }[]>(),
  downloadUrl: text("download_url"),
});

// Create insert schema
export const insertVideoSchema = createInsertSchema(videos);

// Create types
export type InsertVideo = z.infer<typeof insertVideoSchema>;
export type Video = typeof videos.$inferSelect;

// Keep the users table (from existing schema)
export const users = pgTable("users", {
  id: serial("id").primaryKey(),
  username: text("username").notNull().unique(),
  password: text("password").notNull(),
});

export const insertUserSchema = createInsertSchema(users).pick({
  username: true,
  password: true,
});

export type InsertUser = z.infer<typeof insertUserSchema>;
export type User = typeof users.$inferSelect;
