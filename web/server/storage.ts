import { videos, type Video, type InsertVideo, users, type User, type InsertUser } from "@shared/schema";
import { sampleVideos } from "../client/src/lib/videos";

// Modify the interface with any CRUD methods
export interface IStorage {
  getAllVideos(): Promise<Video[]>;
  getVideo(id: number): Promise<Video | undefined>;
  getUser(id: number): Promise<User | undefined>;
  getUserByUsername(username: string): Promise<User | undefined>;
  createUser(user: InsertUser): Promise<User>;
}

export class MemStorage implements IStorage {
  private users: Map<number, User>;
  private videos: Map<number, Video>;
  currentUserId: number;
  currentVideoId: number;

  constructor() {
    this.users = new Map();
    this.videos = new Map();
    this.currentUserId = 1;
    this.currentVideoId = 1;
    
    // Initialize with sample videos
    this.initializeVideos();
  }

  private initializeVideos() {
    // Load sample videos
    for (const video of sampleVideos) {
      this.videos.set(video.id, video);
      
      if (video.id >= this.currentVideoId) {
        this.currentVideoId = video.id + 1;
      }
    }
  }

  async getAllVideos(): Promise<Video[]> {
    return Array.from(this.videos.values());
  }

  async getVideo(id: number): Promise<Video | undefined> {
    return this.videos.get(id);
  }

  async getUser(id: number): Promise<User | undefined> {
    return this.users.get(id);
  }

  async getUserByUsername(username: string): Promise<User | undefined> {
    return Array.from(this.users.values()).find(
      (user) => user.username === username,
    );
  }

  async createUser(insertUser: InsertUser): Promise<User> {
    const id = this.currentUserId++;
    const user: User = { ...insertUser, id };
    this.users.set(id, user);
    return user;
  }
}

export const storage = new MemStorage();
