import { useState, useRef, useEffect } from "react";
import { VideoControls } from "./VideoControls";
import { ProgressBar } from "./ProgressBar";
import { VideoDetails } from "./VideoDetails";
import { Playlist } from "./Playlist";
import { KeyboardShortcuts } from "./KeyboardShortcuts";
import { useVideoPlayer } from "@/hooks/useVideoPlayer";
import { Video } from "@/types";
import { Download, Music, Video as VideoIcon } from "lucide-react";

interface VideoPlayerProps {
  videos: Video[];
}

export function VideoPlayer({ videos }: VideoPlayerProps) {
  const [currentVideoIndex, setCurrentVideoIndex] = useState(0);
  const [showShortcutsModal, setShowShortcutsModal] = useState(false);
  const [showPlaylist, setShowPlaylist] = useState(true);
  const [autoplay, setAutoplay] = useState(true);
  const [showSubtitles, setShowSubtitles] = useState(false);
  
  const currentVideo = videos[currentVideoIndex];
  const containerRef = useRef<HTMLDivElement>(null);
  
  const {
    videoRef,
    isPlaying,
    progress,
    buffered,
    volume,
    isMuted,
    duration,
    currentTime,
    isFullscreen,
    isBuffering,
    showControls,
    togglePlay,
    handleTimeUpdate,
    handleSeek,
    handleVolumeChange,
    toggleMute,
    toggleFullscreen,
    handleKeyboardShortcuts,
    skip,
    setShowControls,
    playbackRate,
    setPlaybackRate,
  } = useVideoPlayer(containerRef);

  const playNextVideo = () => {
    if (currentVideoIndex < videos.length - 1) {
      setCurrentVideoIndex(prev => prev + 1);
    } else {
      setCurrentVideoIndex(0);
    }
  };

  const handleDownload = () => {
    const downloadUrl = currentVideo.downloadUrl || currentVideo.sources[0]?.src;
    if (downloadUrl) {
      // Derive filename and extension from URL or media type
      let extension = '.mp4'; // default
      const urlPath = downloadUrl.split('?')[0]; // remove query params
      const lastDot = urlPath.lastIndexOf('.');
      const lastSlash = urlPath.lastIndexOf('/');
      
      if (lastDot > lastSlash) {
        // URL has a valid extension
        extension = urlPath.slice(lastDot);
      } else if (currentVideo.mediaType === 'audio') {
        // Use audio default
        extension = '.mp3';
      } else {
        // Use video default
        extension = '.mp4';
      }
      
      // Sanitize title for filename
      const sanitizedTitle = currentVideo.title.replace(/[^a-z0-9]/gi, '_');
      const filename = `${sanitizedTitle}${extension}`;
      const link = document.createElement('a');
      link.href = downloadUrl;
      link.download = filename;
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
    }
  };

  useEffect(() => {
    const handleVideoEnded = () => {
      if (autoplay) {
        playNextVideo();
      }
    };

    const videoElement = videoRef.current;
    if (videoElement) {
      videoElement.addEventListener('ended', handleVideoEnded);
      
      return () => {
        videoElement.removeEventListener('ended', handleVideoEnded);
      };
    }
  }, [videoRef, autoplay, currentVideoIndex, videos.length]);

  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      handleKeyboardShortcuts(e);
      
      if (e.key === '?') {
        setShowShortcutsModal(prev => !prev);
        e.preventDefault();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [handleKeyboardShortcuts]);

  // Handle subtitle toggle
  useEffect(() => {
    const mediaElement = videoRef.current;
    if (mediaElement && mediaElement.textTracks) {
      for (let i = 0; i < mediaElement.textTracks.length; i++) {
        const track = mediaElement.textTracks[i];
        track.mode = showSubtitles ? 'showing' : 'hidden';
      }
    }
  }, [showSubtitles, videoRef]);

  const isAudio = currentVideo.mediaType === 'audio';

  return (
    <div className="max-w-[1600px] mx-auto px-4 py-8">
      <div className="flex flex-col lg:flex-row gap-6">
        {/* Main Player Section with Sideways Controls */}
        <div className={`${showPlaylist ? 'lg:w-3/4' : 'w-full'} w-full`}>
          {/* Media Title */}
          <div className="flex items-center gap-3 mb-4">
            {isAudio ? <Music className="w-6 h-6" /> : <VideoIcon className="w-6 h-6" />}
            <h1 className="text-xl md:text-2xl font-semibold">{currentVideo.title}</h1>
          </div>
          
          {/* Player Container with Sideways Controls */}
          <div className="flex flex-col md:flex-row gap-4 bg-black rounded-lg overflow-hidden">
            {/* Media Player */}
            <div 
              ref={containerRef}
              className="flex-1 video-container relative bg-black"
              style={{ aspectRatio: isAudio ? "16/9" : "16/9" }}
              onMouseMove={() => setShowControls(true)}
              onMouseLeave={() => isPlaying && setShowControls(false)}
            >
              {/* Actual Media Element */}
              {isAudio ? (
                <div className="w-full h-full flex items-center justify-center bg-gradient-to-br from-purple-900 to-blue-900">
                  <div className="text-center">
                    <Music className="w-32 h-32 mx-auto mb-4 text-white opacity-50" />
                    <h3 className="text-white text-2xl font-semibold">{currentVideo.title}</h3>
                    <p className="text-gray-300 mt-2">{currentVideo.channel}</p>
                  </div>
                  <audio
                    ref={videoRef as any}
                    className="hidden"
                    onTimeUpdate={handleTimeUpdate}
                  >
                    {currentVideo.sources.map((source, index) => (
                      <source key={index} src={source.src} type={source.type} />
                    ))}
                  </audio>
                </div>
              ) : (
                <video
                  ref={videoRef}
                  className="w-full h-full object-contain"
                  poster={currentVideo.poster}
                  onClick={togglePlay}
                  onTimeUpdate={handleTimeUpdate}
                >
                  {currentVideo.sources.map((source, index) => (
                    <source key={index} src={source.src} type={source.type} />
                  ))}
                  {currentVideo.subtitles?.map((track, index) => (
                    <track
                      key={index}
                      kind="subtitles"
                      src={track.src}
                      srcLang={track.srclang}
                      label={track.label}
                    />
                  ))}
                  Your browser does not support the video tag.
                </video>
              )}
              
              {/* Loading Indicator */}
              {isBuffering && (
                <div className="buffering-indicator absolute inset-0 flex items-center justify-center bg-black bg-opacity-50">
                  <div className="buffering w-16 h-16 border-4 border-accent border-t-transparent rounded-full"></div>
                </div>
              )}
              
              {/* Center Play/Pause Button */}
              {!isPlaying && (
                <div className="absolute inset-0 flex items-center justify-center pointer-events-none">
                  <button
                    className="play-pause-btn bg-control-bg bg-opacity-70 text-white rounded-full p-4 pointer-events-auto"
                    onClick={togglePlay}
                    data-testid="button-center-play"
                  >
                    <span className="material-icons text-4xl">play_arrow</span>
                  </button>
                </div>
              )}
              
              {/* Video Controls Overlay */}
              <div className={`video-controls absolute inset-0 flex flex-col justify-between p-4 transition-opacity duration-300 ${showControls ? 'opacity-100' : 'opacity-0'}`}>
                {/* Top Controls */}
                <div className="flex justify-between items-center">
                  <div className="flex gap-2">
                    <button 
                      className="quality-btn bg-control-bg text-white px-2 py-1 rounded text-sm font-medium flex items-center"
                      data-testid="button-quality"
                    >
                      <span className="material-icons text-sm mr-1">settings</span>
                      <span>1080p</span>
                    </button>
                    <button 
                      className="download-btn bg-control-bg text-white px-2 py-1 rounded text-sm font-medium flex items-center gap-1"
                      onClick={handleDownload}
                      data-testid="button-download"
                    >
                      <Download className="w-4 h-4" />
                      <span className="hidden sm:inline">Download</span>
                    </button>
                  </div>
                  <button 
                    className="close-btn text-white" 
                    onClick={() => setShowShortcutsModal(true)}
                    data-testid="button-shortcuts"
                  >
                    <span className="material-icons">help_outline</span>
                  </button>
                </div>
                
                {/* Bottom Controls */}
                <div className="flex flex-col gap-2">
                  {/* Progress Bar */}
                  <ProgressBar 
                    currentTime={currentTime}
                    duration={duration}
                    progress={progress}
                    buffered={buffered}
                    onSeek={handleSeek}
                  />
                  
                  {/* Video Controls */}
                  <VideoControls 
                    isPlaying={isPlaying}
                    togglePlay={togglePlay}
                    skip={skip}
                    volume={volume}
                    isMuted={isMuted}
                    onVolumeChange={handleVolumeChange}
                    toggleMute={toggleMute}
                    currentTime={currentTime}
                    duration={duration}
                    playbackRate={playbackRate}
                    setPlaybackRate={setPlaybackRate}
                    toggleFullscreen={toggleFullscreen}
                    isFullscreen={isFullscreen}
                    togglePlaylist={() => setShowPlaylist(!showPlaylist)}
                    showSubtitles={showSubtitles}
                    toggleSubtitles={() => setShowSubtitles(!showSubtitles)}
                    hasSubtitles={!!currentVideo.subtitles?.length}
                  />
                </div>
              </div>
            </div>

            {/* Sideways Controls Panel */}
            <div className="md:w-20 w-full bg-gray-900 flex md:flex-col flex-row items-center justify-center md:justify-start gap-4 p-4">
              {/* Play/Pause */}
              <button 
                className="text-white hover:text-accent transition-colors" 
                onClick={togglePlay}
                data-testid="button-side-play"
              >
                <span className="material-icons text-3xl">
                  {isPlaying ? 'pause' : 'play_arrow'}
                </span>
              </button>
              
              {/* Skip Backward */}
              <button 
                className="text-white hover:text-accent transition-colors" 
                onClick={() => skip(-10)}
                data-testid="button-side-skip-back"
              >
                <span className="material-icons text-3xl">replay_10</span>
              </button>
              
              {/* Skip Forward */}
              <button 
                className="text-white hover:text-accent transition-colors" 
                onClick={() => skip(10)}
                data-testid="button-side-skip-forward"
              >
                <span className="material-icons text-3xl">forward_10</span>
              </button>
              
              {/* Volume/Mute */}
              <button 
                className="text-white hover:text-accent transition-colors" 
                onClick={toggleMute}
                data-testid="button-side-mute"
              >
                <span className="material-icons text-3xl">
                  {isMuted ? 'volume_off' : volume > 0.5 ? 'volume_up' : 'volume_down'}
                </span>
              </button>
              
              {/* Download */}
              <button 
                className="text-white hover:text-accent transition-colors" 
                onClick={handleDownload}
                data-testid="button-side-download"
              >
                <Download className="w-8 h-8" />
              </button>
              
              {/* Subtitles */}
              {currentVideo.subtitles && currentVideo.subtitles.length > 0 && (
                <button 
                  className={`text-white hover:text-accent transition-colors ${showSubtitles ? 'text-accent' : ''}`}
                  onClick={() => setShowSubtitles(!showSubtitles)}
                  data-testid="button-side-subtitles"
                >
                  <span className="material-icons text-3xl">subtitles</span>
                </button>
              )}
              
              {/* Fullscreen */}
              <button 
                className="text-white hover:text-accent transition-colors" 
                onClick={toggleFullscreen}
                data-testid="button-side-fullscreen"
              >
                <span className="material-icons text-3xl">
                  {isFullscreen ? 'fullscreen_exit' : 'fullscreen'}
                </span>
              </button>
            </div>
          </div>
          
          {/* Media Details */}
          <VideoDetails video={currentVideo} />
        </div>
        
        {/* Playlist Section */}
        {showPlaylist && (
          <Playlist 
            videos={videos} 
            currentIndex={currentVideoIndex} 
            onSelectVideo={setCurrentVideoIndex} 
            autoplay={autoplay}
            onAutoplayChange={setAutoplay}
          />
        )}
      </div>
      
      {/* Keyboard Shortcuts Modal */}
      <KeyboardShortcuts 
        isOpen={showShortcutsModal} 
        onClose={() => setShowShortcutsModal(false)} 
      />
    </div>
  );
}
