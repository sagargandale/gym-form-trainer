package com.gymform.trainer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gymform.trainer.biomechanics.ExerciseType
import com.gymform.trainer.biomechanics.MuscleGroup
import com.gymform.trainer.ui.theme.GymBackground
import com.gymform.trainer.ui.theme.GymCyan
import com.gymform.trainer.ui.theme.GymLime
import com.gymform.trainer.ui.theme.GymSurface
import com.gymform.trainer.ui.theme.GymSurfaceElevated
import com.gymform.trainer.ui.theme.GymTextPrimary
import com.gymform.trainer.ui.theme.GymTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerSheet(
    selectedExercise: ExerciseType,
    onSelectExercise: (ExerciseType) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GymSurface,
        contentColor = GymTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(horizontal = 20.dp)
        ) {
            Text(
                text = "Workout Library (6 Groups • 60 Exercises)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = GymTextPrimary
            )
            Text(
                text = "10 exercises per muscle group with real-time camera coaching",
                style = MaterialTheme.typography.bodySmall,
                color = GymTextSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search exercise or muscle group...", color = GymTextSecondary) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = GymCyan)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = GymTextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GymLime,
                    unfocusedBorderColor = GymSurfaceElevated,
                    focusedContainerColor = GymSurfaceElevated,
                    unfocusedContainerColor = GymSurfaceElevated,
                    focusedTextColor = GymTextPrimary,
                    unfocusedTextColor = GymTextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(14.dp))

            val trimmed = searchQuery.trim()
            LazyColumn(
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val filteredGroups = MuscleGroup.entries.mapNotNull { group ->
                    val exercises = ExerciseType.forMuscleGroup(group).filter { ex ->
                        trimmed.isEmpty() ||
                            ex.displayName.contains(trimmed, ignoreCase = true) ||
                            group.displayName.contains(trimmed, ignoreCase = true)
                    }
                    if (exercises.isEmpty()) null else group to exercises
                }

                items(filteredGroups, key = { it.first.name }) { (group, exercises) ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = group.displayName.uppercase(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = GymLime
                                )
                                Text(
                                    text = group.tagline,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GymTextSecondary
                                )
                            }
                            Surface(
                                color = GymSurfaceElevated,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "${exercises.size} exercises",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GymCyan,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        exercises.forEach { exercise ->
                            val isSelected = exercise == selectedExercise
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSelected) GymLime.copy(alpha = 0.14f) else GymSurfaceElevated
                                    )
                                    .border(
                                        width = if (isSelected) 1.5.dp else 0.dp,
                                        color = if (isSelected) GymLime else Color.Transparent,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSelectExercise(exercise) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSelected) GymLime else GymBackground.copy(alpha = 0.7f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (exercise.isHoldExercise) {
                                            Icons.Rounded.Timer
                                        } else {
                                            Icons.Rounded.FitnessCenter
                                        },
                                        contentDescription = null,
                                        tint = if (isSelected) GymBackground else GymTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = exercise.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = GymTextPrimary
                                    )
                                    Text(
                                        text = exercise.setupTip,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GymTextSecondary
                                    )
                                }

                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = GymLime,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
