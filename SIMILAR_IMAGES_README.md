# Similar Images Cleaner Feature

This implementation provides a comprehensive "Similar Images Cleaner" feature for the Phone Cleaner Android app using MVVM + Hilt + RecyclerView architecture.

## Features Implemented

### 🎯 Core Functionality
- **Image Detection**: Fetches all images from MediaStore with metadata (id, name, dateTaken, size, width, height, path)
- **Similarity Detection**: Uses perceptual hashing algorithm to detect similar/duplicate images
- **Grouping**: Groups similar images together as "Set 1", "Set 2", etc.
- **Selection Management**: Individual and bulk selection with "Select All" functionality
- **Deletion**: Removes selected duplicate images using ContentResolver.delete()

### 🏗️ Architecture
- **MVVM Pattern**: Clean separation of concerns with ViewModel handling business logic
- **Hilt DI**: Dependency injection for repository and use case
- **Repository Pattern**: Centralized data access with MediaStore integration
- **Use Case**: Business logic encapsulation for image operations

### 🎨 UI Components
- **Material3 Design**: Modern Material Design components
- **RecyclerView**: Nested adapters for grouped image display
- **Coil Integration**: Efficient image loading and caching
- **Smooth Animations**: Selection state transitions
- **Fixed Bottom Bar**: Shows selected count and delete action

## File Structure

```
app/src/main/java/com/example/phonecleaner/
├── data/
│   ├── model/
│   │   ├── ImageMetaData.kt          # Image data model with formatting utilities
│   │   └── ImageGroup.kt             # Group data model with selection logic
│   └── repository/
│       └── ImageRepository.kt         # MediaStore queries and similarity detection
├── domain/
│   └── usecase/
│       └── FindSimilarImagesUseCase.kt # Business logic for image operations
├── ui/
│   ├── viewmodel/
│   │   └── ImageViewModel.kt         # MVVM ViewModel with LiveData
│   ├── adapters/
│   │   ├── ImageGroupAdapter.kt      # RecyclerView adapter for groups
│   │   └── ImageItemAdapter.kt       # RecyclerView adapter for individual images
│   └── fragments/
│       └── SimilarImagesFragment.kt  # Main UI fragment
├── utils/
│   └── ImageHashUtil.kt              # Perceptual hashing and similarity detection
└── di/
    └── Modules.kt                    # Hilt dependency injection setup
```

## Layout Files

```
app/src/main/res/
├── layout/
│   ├── fragment_similar_images.xml   # Main fragment layout
│   ├── item_image_group.xml          # Group header layout
│   └── item_image.xml                # Individual image item layout
├── drawable/
│   ├── ic_arrow_back.xml             # Back navigation icon
│   ├── ic_circle_outline.xml         # Unselected state icon
│   └── ic_check_circle.xml           # Selected state icon
└── navigation/
    └── nav_graph.xml                 # Navigation graph with fragment
```

## Key Features

### 1. Image Similarity Detection
- **Perceptual Hashing**: Generates 64-bit hash for visual similarity
- **Hamming Distance**: Calculates similarity between image hashes
- **Threshold-based Grouping**: Configurable similarity threshold (default: 5)

### 2. Selection Management
- **Individual Selection**: Tap images to select/deselect
- **Group Selection**: Tap group header to select all in group
- **Select All**: Global checkbox for all images
- **Real-time Updates**: Live count and size calculations

### 3. UI/UX Features
- **Material3 Components**: Modern design with proper theming
- **Smooth Animations**: Selection state transitions
- **Efficient Loading**: Coil for image thumbnails with caching
- **Responsive Layout**: Grid layout with proper spacing

### 4. Data Management
- **MediaStore Integration**: Native Android image access
- **Coroutines**: Background processing for heavy operations
- **Error Handling**: Proper error states and user feedback
- **Memory Efficient**: Optimized bitmap loading and recycling

## Usage

### Navigation
```kotlin
// Navigate to Similar Images Cleaner
findNavController().navigate(R.id.action_toolsFragment_to_similarImagesFragment)
```

### ViewModel Usage
```kotlin
// Observe image groups
viewModel.imageGroups.observe(viewLifecycleOwner) { groups ->
    adapter.updateGroups(groups)
}

// Handle selection
viewModel.toggleImageSelection(groupIndex, imageIndex)

// Delete selected images
viewModel.deleteSelectedImages()
```

## Dependencies Added

```kotlin
// Coil for image loading
implementation("io.coil-kt:coil:2.5.0")
```

## Permissions Required

The following permissions are already configured in AndroidManifest.xml:
- `READ_EXTERNAL_STORAGE` - For accessing images
- `WRITE_EXTERNAL_STORAGE` - For deleting images

## Performance Considerations

1. **Background Processing**: All heavy operations run on IO dispatcher
2. **Image Optimization**: Bitmaps are resized and recycled properly
3. **Memory Management**: Efficient thumbnail loading with Coil
4. **Lazy Loading**: Images loaded on-demand in RecyclerView

## Testing

The implementation includes:
- Proper error handling for edge cases
- Null safety throughout the codebase
- Efficient memory usage patterns
- Smooth user interactions

## Future Enhancements

Potential improvements:
1. **Batch Processing**: Process images in smaller batches for better performance
2. **Caching**: Cache similarity results for faster subsequent loads
3. **Advanced Algorithms**: Implement more sophisticated similarity detection
4. **Preview Mode**: Show image previews before deletion
5. **Undo Functionality**: Allow users to undo deletions

## Integration Notes

The feature is fully integrated with the existing app architecture:
- Uses existing Hilt setup
- Follows established navigation patterns
- Maintains consistent UI/UX with the rest of the app
- Properly scoped dependencies and lifecycle management


