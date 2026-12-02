import { VolumeControl } from "./VolumeControl";

interface VideoControlsProps {
  isPlaying: boolean;
  togglePlay: () => void;
  skip: (seconds: number) => void;
  volume: number;
  isMuted: boolean;
  onVolumeChange: (value: number) => void;
  toggleMute: () => void;
  currentTime: number;
  duration: number;
  playbackRate: number;
  setPlaybackRate: (rate: number) => void;
  toggleFullscreen: () => void;
  isFullscreen: boolean;
  togglePlaylist: () => void;
  showSubtitles: boolean;
  toggleSubtitles: () => void;
  hasSubtitles: boolean;
}

export function VideoControls({
  isPlaying,
  togglePlay,
  skip,
  volume,
  isMuted,
  onVolumeChange,
  toggleMute,
  currentTime,
  duration,
  playbackRate,
  setPlaybackRate,
  toggleFullscreen,
  isFullscreen,
  togglePlaylist,
  showSubtitles,
  toggleSubtitles,
  hasSubtitles
}: VideoControlsProps) {
  // Format time to MM:SS
  const formatTime = (time: number) => {
    const minutes = Math.floor(time / 60);
    const seconds = Math.floor(time % 60);
    return `${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}`;
  };

  const playbackRates = [0.5, 0.75, 1.0, 1.25, 1.5, 2.0];
  
  const handlePlaybackRateChange = () => {
    const currentIndex = playbackRates.indexOf(playbackRate);
    const nextIndex = (currentIndex + 1) % playbackRates.length;
    setPlaybackRate(playbackRates[nextIndex]);
  };

  return (
    <div className="flex justify-between items-center">
      <div className="flex items-center gap-4">
        {/* Play/Pause */}
        <button className="play-pause-btn text-white" onClick={togglePlay}>
          <span className="material-icons">
            {isPlaying ? 'pause' : 'play_arrow'}
          </span>
        </button>
        
        {/* Skip Forward/Backward */}
        <button className="skip-backward-btn text-white hidden sm:block" onClick={() => skip(-10)}>
          <span className="material-icons">replay_10</span>
        </button>
        <button className="skip-forward-btn text-white hidden sm:block" onClick={() => skip(10)}>
          <span className="material-icons">forward_10</span>
        </button>
        
        {/* Volume */}
        <VolumeControl 
          volume={volume}
          isMuted={isMuted}
          onVolumeChange={onVolumeChange}
          toggleMute={toggleMute}
        />
        
        {/* Time Display */}
        <div className="time-display text-white text-xs sm:text-sm">
          <span className="current-time">{formatTime(currentTime)}</span>
          <span>/</span>
          <span className="total-time">{formatTime(duration)}</span>
        </div>
      </div>
      
      <div className="flex items-center gap-2 sm:gap-4">
        {/* Playback Speed */}
        <button 
          className="speed-btn text-white text-xs sm:text-sm font-medium hidden sm:block"
          onClick={handlePlaybackRateChange}
        >
          {playbackRate}x
        </button>
        
        {/* Captions */}
        {hasSubtitles && (
          <button 
            className={`captions-btn text-white ${showSubtitles ? 'text-accent' : ''}`}
            onClick={toggleSubtitles}
            data-testid="button-subtitles"
          >
            <span className="material-icons">subtitles</span>
          </button>
        )}
        
        {/* Picture in Picture */}
        <button className="pip-btn text-white hidden sm:block">
          <span className="material-icons">picture_in_picture_alt</span>
        </button>
        
        {/* Playlist Toggle */}
        <button className="playlist-btn text-white" onClick={togglePlaylist}>
          <span className="material-icons">playlist_play</span>
        </button>
        
        {/* Fullscreen */}
        <button className="fullscreen-btn text-white" onClick={toggleFullscreen}>
          <span className="material-icons">
            {isFullscreen ? 'fullscreen_exit' : 'fullscreen'}
          </span>
        </button>
      </div>
    </div>
  );
}
