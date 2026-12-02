import { Video } from "@/types";

// Sample media data - uses public URLs for demonstration
export const sampleVideos: Video[] = [
  {
    id: 1,
    title: "Coastal Sunrise Timelapse",
    description: "Experience the breathtaking view of a coastal sunrise captured in this stunning timelapse video. Watch as the colors of dawn transform the landscape from cool blues to warm golds.",
    mediaType: "video",
    sources: [
      { src: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4", type: "video/mp4" }
    ],
    poster: "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?ixlib=rb-4.0.3&ixid=M3wxMjA3fDB8MHxwaG90by1wYWdlfHx8fGVufDB8fHx8fA%3D%3D&auto=format&fit=crop&w=1920&q=80",
    thumbnail: "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?ixlib=rb-4.0.3&auto=format&fit=crop&w=120&h=68&q=80",
    duration: 15,
    views: "145K",
    likes: "8.2K",
    dislikes: "42",
    channel: "Nature Videos",
    uploadedAgo: "3 days ago",
    downloadUrl: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4"
  },
  {
    id: 2,
    title: "Mountain Aurora Timelapse",
    description: "Watch the stunning aurora borealis dance across the night sky above majestic mountain peaks.",
    mediaType: "video",
    sources: [
      { src: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4", type: "video/mp4" }
    ],
    poster: "https://images.unsplash.com/photo-1682686581221-c12733ca0c9b?ixlib=rb-4.0.3&auto=format&fit=crop&w=1920&q=80",
    thumbnail: "https://images.unsplash.com/photo-1682686581221-c12733ca0c9b?ixlib=rb-4.0.3&auto=format&fit=crop&w=120&h=68&q=80",
    duration: 596,
    views: "245K",
    likes: "12.5K",
    dislikes: "85",
    channel: "Nature Channel",
    uploadedAgo: "1 week ago",
    subtitles: [
      { src: "https://www.w3schools.com/html/subtitles_en.vtt", label: "English", srclang: "en" }
    ],
    downloadUrl: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
  },
  {
    id: 3,
    title: "Ocean Waves - Relaxing Sounds",
    description: "Relaxing ocean waves sounds perfect for meditation, sleep, or focus. High quality audio recording from a peaceful beach.",
    mediaType: "audio",
    sources: [
      { src: "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3", type: "audio/mp3" }
    ],
    poster: "https://images.unsplash.com/photo-1505142468610-359e7d316be0?ixlib=rb-4.0.3&auto=format&fit=crop&w=1920&q=80",
    thumbnail: "https://images.unsplash.com/photo-1505142468610-359e7d316be0?ixlib=rb-4.0.3&auto=format&fit=crop&w=120&h=68&q=80",
    duration: 360,
    views: "892K",
    likes: "45.2K",
    dislikes: "156",
    channel: "Ambient Sounds",
    uploadedAgo: "2 months ago",
    downloadUrl: "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3"
  },
  {
    id: 4,
    title: "Desert Night Sky Timelapse",
    description: "Experience the beauty of the desert under a starry night sky. This timelapse captures the Milky Way rising over ancient rock formations.",
    mediaType: "video",
    sources: [
      { src: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4", type: "video/mp4" }
    ],
    poster: "https://images.unsplash.com/photo-1605196560545-41004030e2f5?ixlib=rb-4.0.3&auto=format&fit=crop&w=1920&q=80",
    thumbnail: "https://images.unsplash.com/photo-1605196560545-41004030e2f5?ixlib=rb-4.0.3&auto=format&fit=crop&w=120&h=68&q=80",
    duration: 654,
    views: "1.2M",
    likes: "78.4K",
    dislikes: "312",
    channel: "Stellar Views",
    uploadedAgo: "3 months ago",
    downloadUrl: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4"
  },
  {
    id: 5,
    title: "Lo-Fi Hip Hop Beat",
    description: "Chill lo-fi hip hop beats perfect for studying, working, or relaxing. Smooth instrumental track with mellow vibes.",
    mediaType: "audio",
    sources: [
      { src: "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3", type: "audio/mp3" }
    ],
    poster: "https://images.unsplash.com/photo-1511379938547-c1f69419868d?ixlib=rb-4.0.3&auto=format&fit=crop&w=1920&q=80",
    thumbnail: "https://images.unsplash.com/photo-1511379938547-c1f69419868d?ixlib=rb-4.0.3&auto=format&fit=crop&w=120&h=68&q=80",
    duration: 360,
    views: "3.5M",
    likes: "215K",
    dislikes: "1.2K",
    channel: "Lo-Fi Beats",
    uploadedAgo: "6 months ago",
    downloadUrl: "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3"
  },
  {
    id: 6,
    title: "Urban Sunset Hyperlapse",
    description: "A fast-paced journey through a bustling cityscape as day turns to night. Watch skyscrapers transform against a colorful sunset backdrop.",
    mediaType: "video",
    sources: [
      { src: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4", type: "video/mp4" }
    ],
    poster: "https://images.unsplash.com/photo-1520034475321-cbe63696469a?ixlib=rb-4.0.3&auto=format&fit=crop&w=1920&q=80",
    thumbnail: "https://images.unsplash.com/photo-1520034475321-cbe63696469a?ixlib=rb-4.0.3&auto=format&fit=crop&w=120&h=68&q=80",
    duration: 15,
    views: "523K",
    likes: "42.7K",
    dislikes: "198",
    channel: "City Visuals",
    uploadedAgo: "2 weeks ago",
    downloadUrl: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4"
  },
  {
    id: 7,
    title: "Jazz Piano Improvisation",
    description: "Smooth jazz piano improvisation with warm, melodic lines. Perfect background music for cafes or evening relaxation.",
    mediaType: "audio",
    sources: [
      { src: "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3", type: "audio/mp3" }
    ],
    poster: "https://images.unsplash.com/photo-1520523839897-bd0b52f945a0?ixlib=rb-4.0.3&auto=format&fit=crop&w=1920&q=80",
    thumbnail: "https://images.unsplash.com/photo-1520523839897-bd0b52f945a0?ixlib=rb-4.0.3&auto=format&fit=crop&w=120&h=68&q=80",
    duration: 360,
    views: "678K",
    likes: "38.9K",
    dislikes: "234",
    channel: "Jazz Sessions",
    uploadedAgo: "1 month ago",
    downloadUrl: "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3"
  },
  {
    id: 8,
    title: "Tropical Storm Cloud Formation",
    description: "Witness the raw power of nature as storm clouds build and evolve over a tropical ocean. This video captures the dramatic formation of cumulonimbus clouds.",
    mediaType: "video",
    sources: [
      { src: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoyrides.mp4", type: "video/mp4" }
    ],
    poster: "https://images.unsplash.com/photo-1534447677768-be436bb09401?ixlib=rb-4.0.3&auto=format&fit=crop&w=1920&q=80",
    thumbnail: "https://images.unsplash.com/photo-1534447677768-be436bb09401?ixlib=rb-4.0.3&auto=format&fit=crop&w=120&h=68&q=80",
    duration: 15,
    views: "867K",
    likes: "65.3K",
    dislikes: "410",
    channel: "Weather Watch",
    uploadedAgo: "1 month ago",
    subtitles: [
      { src: "https://www.w3schools.com/html/subtitles_en.vtt", label: "English", srclang: "en" }
    ],
    downloadUrl: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoyrides.mp4"
  }
];
