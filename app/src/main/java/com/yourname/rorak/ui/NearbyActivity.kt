package com.yourname.rorak.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.yourname.rorak.databinding.ActivityNearbyBinding
import com.yourname.rorak.databinding.ItemVehicleBinding
import com.yourname.rorak.models.SafetyState
import com.yourname.rorak.models.VehicleEntry
import com.yourname.rorak.ui.viewmodel.RorakViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class NearbyActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNearbyBinding

    // Use ViewModelProvider instead of 'by viewModels()' to avoid needing activity-ktx
    private val viewModel: RorakViewModel by lazy {
        ViewModelProvider(this)[RorakViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNearbyBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val adapter = VehicleAdapter()
        binding.recyclerVehicles.layoutManager = LinearLayoutManager(this)
        binding.recyclerVehicles.adapter = adapter

        lifecycleScope.launch {
            viewModel.vehicles.collectLatest { list ->
                adapter.submitList(list)
            }
        }
    }

    private class VehicleAdapter :
        ListAdapter<VehicleEntry, VehicleViewHolder>(
            object : DiffUtil.ItemCallback<VehicleEntry>() {
                override fun areItemsTheSame(oldItem: VehicleEntry, newItem: VehicleEntry): Boolean =
                    oldItem.id == newItem.id

                override fun areContentsTheSame(oldItem: VehicleEntry, newItem: VehicleEntry): Boolean =
                    oldItem == newItem
            }
        ) {

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): VehicleViewHolder {
            val inflater = android.view.LayoutInflater.from(parent.context)
            val view = ItemVehicleBinding.inflate(inflater, parent, false)
            return VehicleViewHolder(view)
        }

        override fun onBindViewHolder(holder: VehicleViewHolder, position: Int) {
            holder.bind(getItem(position))
        }
    }

    private class VehicleViewHolder(
        private val binding: ItemVehicleBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(entry: VehicleEntry) {
            binding.textId.text = entry.id
            binding.textDistance.text = "${entry.distance.toInt()} m"
            binding.textSpeed.text = "${(entry.speed * 3.6).toInt()} km/h"
            binding.textState.text = entry.safetyState.name
            val colorRes = when (entry.safetyState) {
                SafetyState.GREEN -> android.R.color.holo_green_light
                SafetyState.YELLOW -> android.R.color.holo_orange_light
                SafetyState.RED -> android.R.color.holo_red_light
            }
            binding.stateIndicator.setBackgroundColor(
                binding.root.context.getColor(colorRes)
            )
        }
    }
}
