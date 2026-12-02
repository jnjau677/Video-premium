import { Video } from "@/types";

interface VideoDetailsProps {
  video: Video;
}

export function VideoDetails({ video }: VideoDetailsProps) {
  return (
    <div className="mt-4">
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-4">
          <span className="text-sm text-gray-400">{video.views} views</span>
          <span className="text-sm text-gray-400">{video.uploadedAgo}</span>
        </div>
        <div className="flex gap-4">
          <button className="flex items-center gap-1 text-gray-400 hover:text-accent">
            <span className="material-icons">thumb_up</span>
            <span className="text-sm">{video.likes}</span>
          </button>
          <button className="flex items-center gap-1 text-gray-400 hover:text-accent">
            <span className="material-icons">thumb_down</span>
            <span className="text-sm">{video.dislikes}</span>
          </button>
          <button className="flex items-center gap-1 text-gray-400 hover:text-accent">
            <span className="material-icons">share</span>
            <span className="text-sm hidden sm:inline">Share</span>
          </button>
          <button className="flex items-center gap-1 text-gray-400 hover:text-accent">
            <span className="material-icons">playlist_add</span>
            <span className="text-sm hidden sm:inline">Save</span>
          </button>
        </div>
      </div>
      
      <div className="mt-4 pb-4 border-b border-secondary">
        <p className="text-gray-300">{video.description}</p>
      </div>
    </div>
  );
}
