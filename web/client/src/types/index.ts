export interface MediaSource {
  src: string;
  type: string;
}

export interface SubtitleTrack {
  src: string;
  label: string;
  srclang: string;
}

export interface Video {
  id: number;
  title: string;
  description: string;
  mediaType: string;
  sources: MediaSource[];
  poster: string;
  thumbnail: string;
  duration: number;
  views: string;
  likes: string;
  dislikes: string;
  channel: string;
  uploadedAgo: string;
  subtitles?: SubtitleTrack[];
  downloadUrl?: string;
}
