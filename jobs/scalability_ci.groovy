// Scalability focus group. One job per release and suite.
// Umbrella is 10.0. Tentacle is 9.x. Each job deploys only its own suite.

def jobsConfiguration = []

def releases = [
    [name: "umbrella", label: "Umbrella", shortName: "umb", versions: ["10.0"]],
    [name: "tentacle", label: "Tentacle", shortName: "ten", versions: ["9.2", "9.1", "9.0"]]
]
def suites = [
    [
        slug: "agent",
        shortName: "agent",
        label: "Cephadm Agent Regression",
        metadataJob: "cephadm_agent",
        suiteName: "Test Scale Tier-3 Cephadm Agent Scale Regression 151 Hosts"
    ],
    [
        slug: "nfs-mds",
        shortName: "nfs",
        label: "CephFS NFS MDS 10 Node",
        metadataJob: "cephfs_nfs",
        suiteName: "Test Scale CephFS NFS MDS 10 Node Spec Deploy"
    ]
]

releases.each { rel ->
    suites.each { suite ->
        jobsConfiguration.add([
            name: "scalability/scale-${rel.name}-${suite.slug}-ci",
            displayName: "Scale - ${rel.label} - ${suite.label}",
            prefix: "scale-${rel.shortName}-${suite.shortName}",
            metadataJob: suite.metadataJob,
            suiteName: suite.suiteName,
            fg: ["scalability"],
            logLevel: ["ERROR", "INFO", "DEBUG"],
            vpc: ["vpc-scale-tokyo"],
            buildVersion: rel.versions,
            rhelVersion: ["rhel-10", "rhel-9"],
            release: ["stable"],
            buildType: ["IBM"]
        ])
    }
}

folder("scalability") {
    displayName("Scalability")
    description("Agent and CephFS/NFS scale jobs. Metadata: metadata/<release>/scalability.yaml")
}

for (jobConfig in jobsConfiguration) {
    def job = pipelineJob(jobConfig.name) {
        displayName(jobConfig.displayName)

        definition {
            cpsScm {
                scm {
                    git {
                        remote {
                            url("https://github.com/ibmstorage/ceph-qe-jenkins.git")
                            credentials("ceph-qe-sa-pat")
                        }
                        branch("*/main")
                    }
                }
                scriptPath("jobs/pipelines/scalability_ci/Jenkinsfile")
                lightweight(false)
            }

            parameters {
                choiceParam("CLOUD_TYPE", ["ibmc"], "IBM Cloud only. The suite conf is an IBM VPC cluster.")
                stringParam("PREFIX", jobConfig.prefix, "Prefix for instance name")
                choiceParam(
                    "SUITE",
                    [jobConfig.suiteName],
                    "Suite from metadata/<release>/scalability.yaml for this job."
                )
                choiceParam("FG", jobConfig.fg, "Ceph Component")
                stringParam("CEPHCI_REPO", "https://github.com/red-hat-storage/cephci.git", "Ceph CI git repo")
                stringParam("BRANCH", "main", "Ceph CI git branch")
                choiceParam("LOG_LEVEL", jobConfig.logLevel , "Ceph CI log level")
                choiceParam("BUILD_VERSION", jobConfig.buildVersion, "Ceph Version")
                choiceParam("RHEL_VERSION", jobConfig.rhelVersion, "RHEL OS Version")
                choiceParam("BUILD_TYPE", jobConfig.buildType , "IBM build")
                choiceParam("RELEASE", jobConfig.release, "Release type")
                stringParam("REPO", "", "Repository for RPM builds")
                stringParam("HOTFIX_REPO", "", "Hotfix repo")
                stringParam("CONTAINER_IMAGE", "", "Container image URL")
                stringParam("INVENTORY", "", "Ceph CI Inventory file name")

                choiceParam("VM_FLAVOR", ["bx2-2x8", "cx2-4x8", "cx2-8x16"], "IBM Cloud VM profile")

                booleanParam("ENABLE_FIREWALL", false, "Enable firewall")
                booleanParam("SKIP_SUBSCRIPTION", true, "Disable registering VMs with RHEL CDN")
                booleanParam("SKIP_SOS_REPORT", true, "Uncheck to enable SOS Report collection")
                stringParam("CUSTOM_CONFIG", "", "Custom configs with comma separated 'key=value' values")
                stringParam("CUSTOM_IMAGES", "", "Custom images with comma separated values")
                stringParam("ADDITIONAL_ARGS", "", "Additional cephci arguments with comma separated 'key=value' values")
                choiceParam("VPC_NAME", jobConfig.vpc, "IBM Cloud VPC to create/destroy resources")
                stringParam("EMAIL_ADDRESS", "ibm-ceph-qe-devops-alerts@wwpdl.vnet.ibm.com", "Email Address")
            }
        }
    }
}
