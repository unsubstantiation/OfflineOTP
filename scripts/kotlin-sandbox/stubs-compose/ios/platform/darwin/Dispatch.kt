package platform.darwin
class Queue
fun dispatch_queue_create(label: String, attr: Nothing?): Queue = Queue()
fun dispatch_get_main_queue(): Queue = Queue()
fun dispatch_async(queue: Queue, block: () -> Unit) {}
