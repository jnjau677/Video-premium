import express, { type Express } from "express";
import { createServer, type Server } from "http";
import path from "path";
import fs from "fs";
import { storage } from "./storage";
import { dirname } from "path";
import { fileURLToPath } from "url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = dirname(__filename);

export async function registerRoutes(app: Express): Promise<Server> {
  // Video API routes - prefix with /api
  const apiRouter = express.Router();

  // Get all videos
  apiRouter.get("/videos", async (req, res) => {
    try {
      const videos = await storage.getAllVideos();
      res.status(200).json(videos);
    } catch (error) {
      console.error("Error fetching videos:", error);
      res.status(500).json({ message: "Failed to fetch videos" });
    }
  });

  // Get a single video by ID
  apiRouter.get("/videos/:id", async (req, res) => {
    try {
      const videoId = parseInt(req.params.id);
      if (isNaN(videoId)) {
        return res.status(400).json({ message: "Invalid video ID" });
      }

      const video = await storage.getVideo(videoId);
      
      if (!video) {
        return res.status(404).json({ message: "Video not found" });
      }
      
      res.status(200).json(video);
    } catch (error) {
      console.error("Error fetching video:", error);
      res.status(500).json({ message: "Failed to fetch video" });
    }
  });

  // Serve media files (video and audio) from media directory
  apiRouter.get("/media/:filename", (req, res) => {
    const filename = req.params.filename;
    const mediaDir = path.resolve(__dirname, "../media");
    const mediaPath = path.resolve(mediaDir, filename);
    
    // Prevent path traversal using relative path check
    const rel = path.relative(mediaDir, mediaPath);
    if (rel.startsWith('..') || path.isAbsolute(rel)) {
      return res.status(403).json({ message: "Access denied" });
    }
    
    // Whitelist allowed extensions
    const ext = path.extname(filename).toLowerCase();
    const allowedExts = ['.mp4', '.webm', '.mp3', '.ogg', '.wav', '.flac'];
    if (!allowedExts.includes(ext)) {
      return res.status(403).json({ message: "File type not allowed" });
    }
    
    // Check if the file exists
    if (!fs.existsSync(mediaPath)) {
      return res.status(404).json({ message: "Media file not found" });
    }
    
    // Determine content type based on file extension (ext already defined above)
    const contentTypes: Record<string, string> = {
      '.mp4': 'video/mp4',
      '.webm': 'video/webm',
      '.mp3': 'audio/mpeg',
      '.ogg': 'audio/ogg',
      '.wav': 'audio/wav',
      '.flac': 'audio/flac'
    };
    const contentType = contentTypes[ext] || 'application/octet-stream';
    
    // Get file stats
    const stat = fs.statSync(mediaPath);
    const fileSize = stat.size;
    const range = req.headers.range;
    
    if (range) {
      // Handle range request for media streaming
      const parts = range.replace(/bytes=/, "").split("-");
      const start = parseInt(parts[0], 10);
      const end = parts[1] ? parseInt(parts[1], 10) : fileSize - 1;
      
      const chunksize = (end - start) + 1;
      const file = fs.createReadStream(mediaPath, { start, end });
      const head = {
        "Content-Range": `bytes ${start}-${end}/${fileSize}`,
        "Accept-Ranges": "bytes",
        "Content-Length": chunksize,
        "Content-Type": contentType,
      };
      
      res.writeHead(206, head);
      file.pipe(res);
    } else {
      // Handle normal request
      const head = {
        "Content-Length": fileSize,
        "Content-Type": contentType,
      };
      
      res.writeHead(200, head);
      fs.createReadStream(mediaPath).pipe(res);
    }
  });

  // Serve subtitle files
  apiRouter.get("/subtitles/:filename", (req, res) => {
    const filename = req.params.filename;
    const subtitlesDir = path.resolve(__dirname, "../subtitles");
    const subtitlePath = path.resolve(subtitlesDir, filename);
    
    // Prevent path traversal using relative path check
    const rel = path.relative(subtitlesDir, subtitlePath);
    if (rel.startsWith('..') || path.isAbsolute(rel)) {
      return res.status(403).json({ message: "Access denied" });
    }
    
    // Whitelist only .vtt files
    const ext = path.extname(filename).toLowerCase();
    if (ext !== '.vtt') {
      return res.status(403).json({ message: "File type not allowed" });
    }
    
    if (!fs.existsSync(subtitlePath)) {
      return res.status(404).json({ message: "Subtitle file not found" });
    }
    
    res.setHeader('Content-Type', 'text/vtt');
    res.sendFile(subtitlePath);
  });

  // Register all API routes
  app.use("/api", apiRouter);

  const httpServer = createServer(app);

  return httpServer;
}
