import { Video } from "@/types";
import { Toggle } from "../ui/toggle";

interface PlaylistProps {
  videos: Video[];
  currentIndex: number;
  onSelectVideo: (index: number) => void;
  autoplay: boolean;
  onAutoplayChange: (value: boolean) => void;
}

export function Playlist({ 
  videos, 
  currentIndex, 
  onSelectVideo, 
  autoplay, 
  onAutoplayChange 
}: PlaylistProps) {
  // Format video duration to MM:SS
  const formatDuration = (seconds: number) => {
    const minutes = Math.floor(seconds / 60);
    const remainingSeconds = Math.floor(seconds % 60);
    return `${minutes.toString().padStart(2, '0')}:${remainingSeconds.toString().padStart(2, '0')}`;
  };

  return (
    <div className="lg:w-1/4 w-full">
      <div className="bg-secondary bg-opacity-20 rounded-lg p-4">
        <div className="flex items-center justify-between mb-4">
          <h2 className="font-semibold">Up Next</h2>
          <div className="flex items-center">
            <span className="text-xs text-gray-400 mr-2">Autoplay</span>
            <Toggle 
              pressed={autoplay} 
              onPressedChange={onAutoplayChange}
              className="data-[state=on]:bg-accent"
            />
          </div>
        </div>
        
        {/* Playlist Items */}
        {videos.map((video, index) => (
          <div 
            key={video.id}
            className={`video-item flex gap-2 mb-4 cursor-pointer hover:bg-secondary hover:bg-opacity-30 p-2 rounded-lg ${
              index === currentIndex ? 'bg-secondary bg-opacity-30' : ''
            }`}
            onClick={() => onSelectVideo(index)}
          >
            <div className="flex-shrink-0 relative">
              <img 
                src={video.thumbnail} 
                alt={video.title} 
                className="w-24 h-14 object-cover rounded"
              />
              <span className="absolute bottom-1 right-1 text-xs bg-black bg-opacity-70 px-1 rounded">
                {formatDuration(video.duration)}
              </span>
            </div>
            <div className="flex-1 min-w-0">
              <h3 className="text-sm font-medium truncate">{video.title}</h3>
              <p className="text-xs text-gray-400">{video.channel}</p>
              <p className="text-xs text-gray-400">{video.views} views • {video.uploadedAgo}</p>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
