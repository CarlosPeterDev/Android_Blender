/* SPDX-FileCopyrightText: 2026 Blender Authors
 *
 * SPDX-License-Identifier: GPL-2.0-or-later */

/** \file
 * \ingroup GHOST
 *
 * Android: some drivers (for example Adreno 610) lack timeline semaphores. The APK bundles the
 * Khronos emulation layer; enable it only on those devices.
 *
 * Include after the Vulkan headers.
 */

#pragma once

#ifdef __ANDROID__
#  include <android/log.h>
#  include <cstring>
#  include <vector>
#endif

inline constexpr const char *GHOST_VK_TIMELINE_LAYER = "VK_LAYER_KHRONOS_timeline_semaphore";

inline bool GHOST_vulkan_need_timeline_layer(PFN_vkGetInstanceProcAddr get_proc)
{
#ifdef __ANDROID__
  auto enumerate_layers = reinterpret_cast<PFN_vkEnumerateInstanceLayerProperties>(
      get_proc(VK_NULL_HANDLE, "vkEnumerateInstanceLayerProperties"));
  auto create_instance = reinterpret_cast<PFN_vkCreateInstance>(
      get_proc(VK_NULL_HANDLE, "vkCreateInstance"));
  if (enumerate_layers == nullptr || create_instance == nullptr) {
    return false;
  }

  uint32_t layer_count = 0;
  enumerate_layers(&layer_count, nullptr);
  std::vector<VkLayerProperties> layers(layer_count);
  enumerate_layers(&layer_count, layers.data());
  bool layer_available = false;
  for (const VkLayerProperties &layer : layers) {
    layer_available |= strcmp(layer.layerName, GHOST_VK_TIMELINE_LAYER) == 0;
  }
  if (!layer_available) {
    return false;
  }

  /* Ask the driver itself, without the layer. */
  VkApplicationInfo app_info = {VK_STRUCTURE_TYPE_APPLICATION_INFO};
  app_info.apiVersion = VK_API_VERSION_1_1;
  VkInstanceCreateInfo create_info = {VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO};
  create_info.pApplicationInfo = &app_info;
  VkInstance instance = VK_NULL_HANDLE;
  if (create_instance(&create_info, nullptr, &instance) != VK_SUCCESS) {
    return false;
  }
  auto destroy_instance = reinterpret_cast<PFN_vkDestroyInstance>(
      get_proc(instance, "vkDestroyInstance"));
  auto enumerate_devices = reinterpret_cast<PFN_vkEnumeratePhysicalDevices>(
      get_proc(instance, "vkEnumeratePhysicalDevices"));
  auto get_features = reinterpret_cast<PFN_vkGetPhysicalDeviceFeatures2>(
      get_proc(instance, "vkGetPhysicalDeviceFeatures2"));

  uint32_t device_count = 0;
  enumerate_devices(instance, &device_count, nullptr);
  std::vector<VkPhysicalDevice> devices(device_count);
  enumerate_devices(instance, &device_count, devices.data());

  bool needed = false;
  for (VkPhysicalDevice device : devices) {
    VkPhysicalDeviceTimelineSemaphoreFeatures timeline = {
        VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_TIMELINE_SEMAPHORE_FEATURES};
    VkPhysicalDeviceFeatures2 features = {VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_FEATURES_2, &timeline};
    get_features(device, &features);
    needed |= timeline.timelineSemaphore == VK_FALSE;
  }
  destroy_instance(instance, nullptr);
  __android_log_print(ANDROID_LOG_INFO,
                      "blender",
                      "Timeline semaphore layer: %s",
                      needed ? "enabled" : "not needed");
  return needed;
#else
  (void)get_proc;
  return false;
#endif
}
